package com.chemiera.chera.machine;

import static com.chemiera.chera.machine.WorkshopUtilities.*;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.gear.Gear;
import com.machinera.mhera.access.MachineAccess;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjLongConsumer;
import java.util.function.ToLongFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** One machine per local controller. Wires carry short-lived permits, radio carries orders only. */
final class WorkshopControl {
    static final String CONTROLLER = "workshop_controller";
    static final int UNBOUND = 1,
            OFFLINE = 2,
            POWER = 3,
            HOLD = 4,
            RETURN = 5,
            WAITING = 6,
            WORKING = 7,
            FULL = 8,
            RADIO = 9,
            MISSING = 10,
            STOPPED = 11,
            CLEANROOM = 12;
    private static final int PULSE = 10;
    private static final int MAX_LINKS = 8;
    private static final int MAX_ORDER = DispatchMath.MAX_ORDER;

    final ProcessNode node;
    final WorkshopUtilities utilities;
    private final boolean controller;
    long token;
    private long peer;
    private long heartbeat = Long.MIN_VALUE;
    private String product = "";
    private boolean liquid;
    private final Set<String> permitted = new LinkedHashSet<>();
    private final Set<Long> meters = new LinkedHashSet<>();
    private int highlighted;
    private final List<Supply> sources = new ArrayList<>();
    private int policy, setting = 1, remaining, lots, received, unshipped, observed;
    private boolean radio;
    private String program = "", lastBatch = "";

    private record Consumption(String id, boolean fluid, int amount) {}

    private final List<Consumption> consumed = new ArrayList<>();
    private long customer;
    private int inTransit;
    int status;
    private List<DispatchMath.Route> previous = List.of();
    private List<DispatchMath.Lot> plan = List.of();
    private int planned = -1, strategy = -1;

    private static final class Supply {
        final long pos, key;
        final String product;
        final boolean fluid;
        int outstanding, local;

        Supply(long pos, long key, String product, boolean fluid) {
            this.pos = pos;
            this.key = key;
            this.product = product;
            this.fluid = fluid;
        }
    }

    WorkshopControl(ProcessNode node) {
        this.node = node;
        controller = node.machine().equals(CONTROLLER);
        utilities = !controller && device(node.machine()) ? new WorkshopUtilities(node) : null;
    }

    static boolean device(String name) {
        return switch (name) {
            case CONTROLLER, CABINET, METER, STATION, VALVE -> true;
            default -> false;
        };
    }

    static boolean panelField(int i) {
        return i >= 20 && i <= 25 || i >= 28 && i <= 33;
    }

    static boolean interact(ProcessNode node, Player player, InteractionHand hand) {
        var card = player.getItemInHand(hand);
        if (!card.is(Chemiera.item("dispatch_card"))) return false;
        if (!(player instanceof ServerPlayer p)
                || !(node.getLevel() instanceof ServerLevel level)
                || !node.stillValid(p)
                || !MachineAccess.mayConfigure(node, p)) return true;
        String result = card.getCount() == 1 ? pair(level, p, node, card) : "single";
        Gear.say(p, Component.translatable("gui.chera.dispatch." + result), true);
        return true;
    }

    private static String pair(
            ServerLevel level, ServerPlayer player, ProcessNode n, ItemStack card) {
        String selection = Gear.text(card, "station");
        if (selection.isEmpty()) {
            if (CONTROLLER.equals(n.machine())) {
                var owner = n.dispatch;
                if (owner.token == 0) {
                    do owner.token = level.getRandom().nextLong();
                    while (owner.token == 0);
                    n.setChanged();
                }
                Gear.putNumber(card, "station_x", n.getBlockPos().getX());
                Gear.putNumber(card, "station_y", n.getBlockPos().getY());
                Gear.putNumber(card, "station_z", n.getBlockPos().getZ());
                Gear.putText(card, "station", signature(level, player, owner.token));
                return "first";
            }
            if (n.dispatch == null || n.dispatch.token == 0) return "use_controller";
            if (n.reserved()) return "busy";
            if (METER.equals(n.machine())) {
                var supervisor = at(level, BlockPos.of(n.dispatch.peer));
                if (supervisor != null
                        && CONTROLLER.equals(supervisor.machine())
                        && supervisor.dispatch.owns(n)) {
                    supervisor.dispatch.meters.remove(n.getBlockPos().asLong());
                    supervisor.setChanged();
                }
            }
            n.dispatch = device(n.machine()) ? new WorkshopControl(n) : null;
            n.setChanged();
            return "released";
        }
        Gear.putText(card, "station", "");
        var pos =
                new BlockPos(
                        Gear.number(card, "station_x"),
                        Gear.number(card, "station_y"),
                        Gear.number(card, "station_z"));
        ProcessNode source = at(level, pos);
        if (source == null
                || !CONTROLLER.equals(source.machine())
                || !level.mayInteract(player, pos)
                || !signature(level, player, source.dispatch.token).equals(selection))
            return "invalid";
        if (source == n) return "cleared";
        return source.dispatch.attach(level, n);
    }

    private static String signature(ServerLevel level, ServerPlayer player, long token) {
        return level.dimension() + "/" + player.getUUID() + "/" + token;
    }

    private static ProcessNode at(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos)
                        && level.getBlockEntity(pos) instanceof ProcessNode machine
                        && !machine.isRemoved()
                ? machine
                : null;
    }

    private String attach(ServerLevel level, ProcessNode other) {
        if (CONTROLLER.equals(other.machine())) return link(level, other.dispatch);
        if (other.reserved()) return "busy";
        var binding = other.dispatch;
        if (binding != null && binding.token != 0 && !owns(other)) return "occupied";
        if (device(other.machine())) {
            if (METER.equals(other.machine())) {
                if (meters.size() >= MAX_LINKS && !meters.contains(other.getBlockPos().asLong()))
                    return "limit";
                meters.add(other.getBlockPos().asLong());
                node.setChanged();
            }
            binding.token = token;
            binding.peer = node.getBlockPos().asLong();
            other.setChanged();
            return "field";
        }
        if (other.machine().equals(Electronics.BENCH)) return "manual";
        String id = other.selectedProcessId();
        Process recipe = Catalog.process(id);
        if (recipe == null || !other.recipes.contains(recipe)) return "choose";
        if (!permitted.isEmpty() && peer != other.getBlockPos().asLong()) return "occupied";
        if (permitted.contains(id)) {
            if (permitted.size() == 1) return "reset_hint";
            permitted.remove(id);
            if (binding != null) binding.program = "";
            node.setChanged();
            return "removed";
        }
        if (permitted.size() >= DispatchMath.MAX_OPTIONS) return "limit";
        if (permitted.isEmpty()) {
            Part p = first(recipe.itemsOut());
            liquid = p == null;
            if (liquid) p = first(recipe.fluidsOut());
            if (p == null) return "wrong_product";
            product = p.id();
            setting = liquid ? 1000 : 1;
            peer = other.getBlockPos().asLong();
        }
        if (yieldOf(recipe) == 0) return "wrong_product";
        permitted.add(id);
        if (binding == null) other.dispatch = binding = new WorkshopControl(other);
        binding.token = token;
        binding.peer = node.getBlockPos().asLong();
        binding.product = product;
        binding.liquid = liquid;
        other.setChanged();
        node.setChanged();
        return "registered";
    }

    private static Part first(List<Part> parts) {
        for (var part : parts) if (part.guaranteedAmount() > 0) return part;
        return null;
    }

    private int yieldOf(Process p) {
        return amount(liquid ? p.fluidsOut() : p.itemsOut(), product);
    }

    private Process highlightedRecipe() {
        if (permitted.isEmpty()) return null;
        return Catalog.process(
                permitted.stream().skip(highlighted % permitted.size()).findFirst().orElse(""));
    }

    // Keep the existing liquid bit and encode the actual output slot above it.
    private int productSlot() {
        var recipe = highlightedRecipe();
        int flag = liquid ? 1 : 0;
        if (recipe == null) return flag;
        var parts = liquid ? recipe.fluidsOut() : recipe.itemsOut();
        for (int i = 0; i < parts.size(); ++i)
            if (parts.get(i).id().equals(product)) return (i << 1) | flag;
        return flag;
    }

    private record Output(String id, boolean fluid) {}

    private boolean cycleProduct(ProcessNode worker) {
        if (worker == null
                || worker.reserved()
                || !worker.dispatch.lastBatch.isEmpty()
                || remaining != 0
                || unshipped != 0
                || customer != 0) return false;
        var recipe = highlightedRecipe();
        if (recipe == null) return false;
        var choices = new ArrayList<Output>();
        for (Part p : recipe.itemsOut()) {
            if (p.guaranteedAmount() > 0) choices.add(new Output(p.id(), false));
        }
        for (Part p : recipe.fluidsOut()) {
            if (p.guaranteedAmount() > 0) choices.add(new Output(p.id(), true));
        }
        for (String id : permitted) {
            var other = Catalog.process(id);
            if (other == null) return false;
            choices.removeIf(
                    o -> amount(o.fluid ? other.fluidsOut() : other.itemsOut(), o.id) <= 0);
        }
        if (choices.size() < 2) return false;
        int index = choices.indexOf(new Output(product, liquid));
        var next = choices.get((index + 1) % choices.size());
        product = worker.dispatch.product = next.id;
        liquid = worker.dispatch.liquid = next.fluid;
        worker.dispatch.program = "";
        worker.setChanged();
        setting = liquid ? 1000 : 1;
        observed = stock(worker);
        planned = -1;
        lots = 0;
        plan = List.of();
        return true;
    }

    private static int amount(List<Part> parts, String id) {
        for (var part : parts) if (part.id().equals(id)) return part.guaranteedAmount();
        return 0;
    }

    private String link(ServerLevel level, WorkshopControl supplier) {
        for (int i = 0; i < sources.size(); i++) {
            if (sources.get(i).pos == supplier.node.getBlockPos().asLong()) {
                sources.remove(i);
                if (supplier.customer == token) supplier.customer = 0;
                supplier.node.setChanged();
                node.setChanged();
                return "unlinked";
            }
        }
        if (sources.size() >= MAX_LINKS) return "limit";
        if (product.isEmpty() || supplier.product.isEmpty()) return "choose";
        if (supplier.customer != 0 && supplier.customer != token) return "occupied";
        boolean uses = false;
        for (String id : permitted) {
            var p = Catalog.process(id);
            if (p != null
                    && amount(supplier.liquid ? p.fluidsIn() : p.itemsIn(), supplier.product) > 0)
                uses = true;
        }
        if (!uses) return "wrong_product";
        for (var source : sources) {
            if (supplier.product.equals(source.product) && supplier.liquid == source.fluid)
                return "occupied";
        }
        if (!supplier.acyclic(level, token, new HashSet<>())) return "cycle";
        sources.add(
                new Supply(
                        supplier.node.getBlockPos().asLong(),
                        supplier.token,
                        supplier.product,
                        supplier.liquid));
        supplier.customer = token;
        supplier.node.setChanged();
        node.setChanged();
        return "linked";
    }

    private boolean acyclic(ServerLevel level, long requester, Set<Long> visited) {
        if (requester == token || visited.size() >= 64 || !visited.add(token)) return false;
        for (var link : sources) {
            var next = supplier(level, link);
            if (next == null || !next.acyclic(level, requester, visited)) return false;
        }
        return true;
    }

    private WorkshopControl supplier(ServerLevel level, Supply supply) {
        ProcessNode remote = at(level, BlockPos.of(supply.pos));
        if (remote == null || !CONTROLLER.equals(remote.machine())) return null;
        var upstream = remote.dispatch;
        return upstream.token == supply.key
                        && upstream.customer == token
                        && upstream.product.equals(supply.product)
                        && upstream.liquid == supply.fluid
                ? upstream
                : null;
    }

    private boolean owns(ProcessNode other) {
        return other != null
                && token != 0
                && other.dispatch != null
                && other.dispatch.token == token
                && other.dispatch.peer == node.getBlockPos().asLong();
    }

    private ProcessNode machine(ServerLevel level) {
        if (permitted.isEmpty()) return null;
        var worker = at(level, BlockPos.of(peer));
        return owns(worker) ? worker : null;
    }

    boolean linked(ServerLevel level) {
        long time = level.getGameTime();
        return token != 0 && heartbeat <= time && heartbeat >= time - PULSE;
    }

    private List<ProcessNode> wired(ServerLevel level) {
        var cable = Chemiera.block("signal_wire");
        var antenna = Chemiera.block("wireless_terminal");
        var queue = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        var devices = new ArrayList<ProcessNode>();
        var origin = node.getBlockPos();
        radio = false;
        visited.add(origin);
        queue.add(origin);
        int wires = 0;
        while (!queue.isEmpty()) {
            BlockPos here = queue.removeFirst();
            for (Direction direction : SIDES) {
                var p = here.relative(direction);
                if (!visited.add(p) || !level.hasChunkAt(p)) continue;
                var state = level.getBlockState(p);
                if (state.is(cable)) {
                    if (wires++ < 128) queue.add(p);
                } else if (state.is(antenna)) {
                    radio = true;
                } else if (state.getBlock() instanceof ProcessBlock) {
                    var field = at(level, p);
                    if (owns(field)) {
                        field.dispatch.heartbeat = level.getGameTime();
                        devices.add(field);
                    }
                }
            }
        }
        return devices;
    }

    boolean authorized(ServerLevel level) {
        if (!linked(level) || program.isEmpty() || !program.equals(node.selectedProcessId()))
            return false;
        ProcessNode master = at(level, BlockPos.of(peer));
        if (master == null
                || !CONTROLLER.equals(master.machine())
                || !master.dispatch.owns(node)
                || master.value(13) != 0) return false;
        var supervisor = master.dispatch;
        return supervisor.remaining > 0
                && supervisor.permitted.contains(program)
                && supervisor.peer == node.getBlockPos().asLong();
    }

    // Covers direct sided pipes too. A pipe cannot refill the previous reagent while
    // a valve is returning it, nor fill an inlet reserved for the following batch.
    int dose(String id, int held, int requested) {
        if (utilities != null && utilities.blocksRefill(id)) return 0;
        if (utilities != null || controller) return requested;
        if (node.reserved()
                || !(node.getLevel() instanceof ServerLevel level)
                || !authorized(level)) return 0;
        Process current = Catalog.process(program);
        if (current == null) return 0;
        return Math.max(0, Math.min(requested, amount(current.fluidsIn(), id) - held));
    }

    void finished(Process recipe, List<Part> actualItems, List<Part> fluids) {
        // Retain the receipt on the worker until acknowledged. The controller may be unloaded.
        received = amount(liquid ? fluids : actualItems, product);
        lastBatch = recipe.id();
        recordConsumption(recipe);
        program = "";
        node.setChanged();
    }

    private void recordConsumption(Process recipe) {
        consumed.clear();
        if (recipe == null) return;
        for (var p : recipe.itemsIn()) consumed.add(new Consumption(p.id(), false, p.amount()));
        for (var p : recipe.fluidsIn()) consumed.add(new Consumption(p.id(), true, p.amount()));
    }

    private void collect(ProcessNode worker) {
        var pending = worker.dispatch;
        if (pending.lastBatch.isEmpty()) return;
        remaining = Math.max(0, remaining - pending.received);
        for (Supply source : sources) {
            for (Consumption use : pending.consumed) {
                if (source.fluid != use.fluid || !source.product.equals(use.id)) continue;
                // Debit observed stock first. Credit only the part consumed before it
                // could be observed. The next poll handles any remaining stock increase.
                int rest = Math.max(0, source.local - use.amount);
                source.outstanding =
                        DispatchMath.outstanding(
                                source.outstanding, source.local, use.amount, rest);
                source.local = rest;
                break;
            }
        }
        observed += pending.received;
        pending.received = 0;
        pending.lastBatch = "";
        pending.consumed.clear();
        worker.setChanged();
        node.setChanged();
        reconcileStock(worker);
    }

    private int stock(ProcessNode worker) {
        return quantity(worker, product, liquid, true);
    }

    private void reconcileStock(ProcessNode worker) {
        int present = stock(worker);
        int shipped = Math.max(0, observed - present);
        if (shipped > 0 && unshipped > 0) {
            unshipped = Math.max(0, unshipped - shipped);
            node.setChanged();
        }
        if (observed != present) {
            observed = present;
            node.setChanged();
        }
    }

    private static int quantity(
            ProcessNode worker, String product, boolean liquid, boolean output) {
        int count = 0;
        if (liquid) {
            int first = output ? FluidBank.OUTPUT : 0;
            for (int i = first; i < first + 4; ++i)
                if (product.equals(worker.tanks.id(i))) count += worker.tanks.count(i);
        } else {
            int first = output ? ProcessNode.OUTPUT : 0;
            for (int i = first; i < first + 6; ++i)
                if (product.equals(worker.itemId(i))) count += worker.getItem(i).getCount();
        }
        return count;
    }

    private int request(ServerLevel level, int wanted) {
        var worker = machine(level);
        if (worker == null
                || !linked(level)
                || !worker.dispatch.linked(level)
                || !radio
                || node.value(13) != 0) return 0;
        if (worker.reserved() || !worker.dispatch.lastBatch.isEmpty()) return 0;
        reconcileStock(worker);
        int accepted = Math.min(wanted, MAX_ORDER - unshipped);
        int supplied = Math.min(accepted, Math.max(0, stock(worker) - unshipped));
        int make = Math.min(accepted - supplied, MAX_ORDER - remaining);
        if (make + supplied > 0) {
            remaining += make;
            unshipped += make + supplied;
            node.setChanged();
        }
        return make + supplied;
    }

    private int required(Supply source) {
        int need = 0;
        for (var lot : plan) {
            var p = Catalog.process(lot.id());
            if (p == null) continue;
            int per = amount(source.fluid ? p.fluidsIn() : p.itemsIn(), source.product);
            need = Math.min(MAX_ORDER, need + lot.count() * per);
        }
        return need;
    }

    private static int onHand(
            ProcessNode worker, List<ProcessNode> network, String id, boolean fluid) {
        int local = quantity(worker, id, fluid, false);
        if (fluid) {
            for (var device : network)
                if (VALVE.equals(device.machine()))
                    local += device.dispatch.utilities.liquidFor(worker, id);
        }
        return local;
    }

    private boolean replenish(
            ServerLevel level, ProcessNode worker, List<ProcessNode> network, boolean order) {
        boolean reachable = true;
        inTransit = 0;
        for (Supply source : sources) {
            int local = onHand(worker, network, source.product, source.fluid);
            if (local != source.local) {
                source.outstanding =
                        DispatchMath.outstanding(source.outstanding, source.local, 0, local);
                source.local = local;
                node.setChanged();
            }
            int due = order ? Math.max(0, required(source) - local - source.outstanding) : 0;
            var upstream = radio ? supplier(level, source) : null;
            if (due > 0) {
                int accepted = upstream == null ? 0 : upstream.request(level, due);
                if (accepted > 0) {
                    source.outstanding += accepted;
                    node.setChanged();
                }
                if (accepted < due) reachable = false;
            }
            inTransit += source.outstanding;
        }
        return reachable;
    }

    private boolean supplied(
            ProcessNode worker, List<ProcessNode> network, Part part, boolean fluid) {
        if (onHand(worker, network, part.id(), fluid) >= part.amount()) return true;
        for (var source : sources)
            if (source.fluid == fluid && source.product.equals(part.id())) return true;
        return false;
    }

    private void prepare(ProcessNode worker, List<ProcessNode> network, int grade) {
        var routes = new ArrayList<DispatchMath.Route>();
        var waiting = new ArrayList<DispatchMath.Route>();
        for (String id : permitted) {
            Process p = Catalog.process(id);
            if (p == null
                    || !worker.recipes.contains(p)
                    || !worker.fab.dispatchable(p)
                    || yieldOf(p) <= 0) continue;
            if (p.fluidsIn().size() > worker.layout.inputFluids(worker.expanded())
                    || p.fluidsOut().size() > worker.layout.outputFluids(worker.expanded())
                    || !worker.tray() && com.chemiera.chera.ProcessData.needsTray(p)) continue;
            String catalyst = worker.itemId(ProcessNode.CATALYST);
            if (!p.catalyst().isEmpty() && !catalyst.isEmpty() && !p.catalyst().equals(catalyst))
                continue;
            int raw = 0;
            for (var item : p.itemsIn()) raw += item.amount() * 1000;
            for (var fluid : p.fluidsIn()) raw += fluid.amount();
            var point = new ProcessMath.Settings(worker.value(9), worker.value(10));
            var estimate = ProcessMath.forecast(p, point, worker.value(11));
            if (grade > 0) estimate = Fabrication.forecast(estimate, grade);
            int output = amount(liquid ? estimate.fluids() : estimate.items(), product);
            if (output > 0) {
                var route =
                        new DispatchMath.Route(id, output, estimate.ticks(), raw, estimate.total());
                boolean canSupply =
                        p.itemsIn().stream()
                                        .allMatch(part -> supplied(worker, network, part, false))
                                && p.fluidsIn().stream()
                                        .allMatch(part -> supplied(worker, network, part, true));
                (canSupply ? routes : waiting).add(route);
            }
        }
        if (routes.isEmpty()) routes = waiting;
        if (planned == remaining && strategy == policy && previous.equals(routes)) return;
        planned = remaining;
        strategy = policy;
        previous = routes;
        plan = DispatchMath.plan(routes, remaining, policy);
        lots = plan.stream().mapToInt(DispatchMath.Lot::count).sum();
    }

    private int schedule(ServerLevel level) {
        radio = false;
        if (!node.spend(40)) return POWER;
        heartbeat = level.getGameTime();
        List<ProcessNode> network = wired(level);
        boolean hold = false, publicLoad = false;
        int present = 0;
        for (var field : network) {
            if (METER.equals(field.machine())) {
                if (meters.contains(field.getBlockPos().asLong())) ++present;
                hold |= field.value(13) != 0 || field.dispatch.utilities.inhibited;
            }
            if (STATION.equals(field.machine()))
                publicLoad |= field.dispatch.utilities.contractAt >= level.getGameTime() - 20;
        }
        // A disconnected interlock must not silently grant permission to start a batch.
        boolean lostMeter = present != meters.size();
        for (var field : network) {
            if (CABINET.equals(field.machine()))
                field.dispatch.utilities.command(remaining > 0, publicLoad, hold || lostMeter);
        }
        if (permitted.isEmpty()) return UNBOUND;
        var worker = machine(level);
        if (worker == null || !network.contains(worker)) return OFFLINE;
        worker.dispatch.program = "";
        collect(worker);
        reconcileStock(worker);
        if (worker.reserved()) {
            replenish(level, worker, network, false);
            return switch (worker.value(8)) {
                case ProcessNode.NO_ROOM -> FULL;
                case ProcessNode.NO_ENERGY -> POWER;
                case Electronics.AIR -> CLEANROOM;
                default -> WORKING;
            };
        }
        if (lostMeter) return OFFLINE;
        if (hold || worker.value(13) != 0) return HOLD;
        if (remaining <= 0) {
            replenish(level, worker, network, false);
            return 0;
        }
        worker.preferYield(policy == 1);
        int grade = Electronics.wafer(worker.machine()) ? worker.fab.count(level) : -1;
        if (grade == 0) {
            // The nominal four-die recipe is not a deliverable yield in an unready room.
            plan = List.of();
            planned = -1;
            lots = 0;
            replenish(level, worker, network, false);
            return CLEANROOM;
        }
        prepare(worker, network, grade);
        if (plan.isEmpty()) return MISSING;
        boolean upstream = replenish(level, worker, network, true);
        Process recipe = Catalog.process(plan.get(0).id());
        if (recipe == null) return MISSING;
        if (!recipe.id().equals(worker.selectedProcessId()) && !worker.selectProcess(recipe.id()))
            return MISSING;
        for (var field : network) {
            if (!VALVE.equals(field.machine())) continue;
            var valve = field.dispatch.utilities;
            if (valve.returning(worker) || valve.changeFluid(level, worker, recipe)) return RETURN;
        }
        for (int i = 0; i < worker.layout.inputFluids(); ++i) {
            if (worker.inputAmount(i) == 0 || amount(recipe.fluidsIn(), worker.inputId(i)) > 0)
                continue;
            for (var field : network) {
                if (VALVE.equals(field.machine())
                        && field.dispatch.utilities.reclaim(level, worker, i)) break;
            }
            return RETURN;
        }
        worker.dispatch.program = recipe.id();
        for (var field : network) {
            if (VALVE.equals(field.machine())) field.dispatch.utilities.feed(level, worker, recipe);
        }
        if (worker.value(8) == ProcessNode.NO_ROOM) return FULL;
        if (worker.value(8) == ProcessNode.NO_ENERGY) return POWER;
        return upstream ? WAITING : RADIO;
    }

    void tick(ServerLevel level) {
        if (utilities != null) {
            utilities.tick(level, this);
            return;
        }
        if (heartbeat == Long.MIN_VALUE
                || level.getGameTime() - heartbeat >= PULSE
                || heartbeat > level.getGameTime()) status = schedule(level);
        node.display(remaining, Math.max(setting, remaining), "", status == WORKING);
    }

    boolean configure(int button) {
        if (utilities != null) return utilities.configure(button);
        if (!(node.getLevel() instanceof ServerLevel level)) return false;
        var worker = machine(level);
        int step = liquid ? 100 : 1;
        switch (button) {
            case 28 -> setting = Math.max(step, setting - step);
            case 29 -> setting = Math.min(MAX_ORDER, setting + step);
            case 30 -> setting = Math.min(MAX_ORDER, setting + (liquid ? 1000 : 16));
            case 31 -> policy = (policy + 1) % 3;
            case 32 -> {
                if (worker == null) return false;
                collect(worker);
                reconcileStock(worker);
                int ready = remaining == 0 ? Math.max(0, stock(worker) - unshipped) : 0;
                remaining = Math.min(MAX_ORDER, remaining + Math.max(0, setting - ready));
            }
            case 33 -> {
                if (node.value(13) == 0 || worker != null && worker.reserved()) return false;
                for (var source : sources) source.outstanding = 0;
                inTransit = 0;
            }
            case 34 -> {
                if (node.value(13) == 0 || worker != null && worker.reserved()) return false;
                if (worker != null) {
                    worker.dispatch = null;
                    worker.setChanged();
                }
                for (var link : sources) {
                    var upstream = supplier(level, link);
                    if (upstream != null) {
                        upstream.customer = 0;
                        upstream.node.setChanged();
                    }
                }
                for (var field : wired(level)) {
                    if (field.dispatch.utilities == null) continue;
                    field.dispatch = new WorkshopControl(field);
                    field.setChanged();
                }
                meters.clear();
                token = peer = customer = 0;
                remaining = unshipped = observed = inTransit = lots = 0;
                product = "";
                liquid = false;
                setting = 1;
                permitted.clear();
                sources.clear();
                previous = List.of();
                plan = List.of();
            }
            case 35 -> {
                if (node.value(13) == 0 || worker != null && worker.reserved()) return false;
                remaining = unshipped = 0;
            }
            case 36 -> {
                if (permitted.isEmpty()) return false;
                highlighted = (highlighted + 1) % permitted.size();
            }
            case 37 -> {
                if (!cycleProduct(worker)) return false;
            }
            default -> {
                return false;
            }
        }
        node.setChanged();
        return true;
    }

    private static int processIndex(String id) {
        var p = Catalog.process(id);
        return p == null ? 0 : Catalog.processes().indexOf(p) + 1;
    }

    int value(int index) {
        int field = index < 26 ? index - 20 : index - 22;
        if (field == 0) return node.value(13) == 0 ? status : STOPPED;
        if (utilities != null) return utilities.value(field);
        return switch (field) {
            case 1 -> policy;
            case 2 -> setting;
            case 3 -> remaining;
            case 4 -> productSlot();
            case 5 -> permitted.size();
            case 6 -> lots;
            case 7 -> sources.size();
            case 8 -> inTransit;
            case 9 -> radio ? 1 : 0;
            case 10 ->
                    permitted.isEmpty()
                            ? 0
                            : processIndex(
                                    permitted.stream()
                                            .skip(highlighted % permitted.size())
                                            .findFirst()
                                            .orElse(""));
            case 11 -> plan.isEmpty() ? 0 : processIndex(plan.get(0).id());
            default -> 0;
        };
    }

    void save(ObjLongConsumer<String> number, BiConsumer<String, String> text) {
        if (token == 0) return;
        number.accept("ControlToken", token);
        number.accept("ControlPeer", peer);
        text.accept("ControlProduct", product);
        number.accept("ControlLiquid", liquid ? 1 : 0);
        if (!controller) {
            number.accept("ControlFinished", received);
            text.accept("ControlLast", lastBatch);
            if (VALVE.equals(node.machine())) {
                text.accept("ControlDose", utilities.lastDose);
                number.accept("ControlDraining", utilities.draining ? 1 : 0);
            }
            if (!consumed.isEmpty()) {
                number.accept("ControlUsed", consumed.size());
                for (int i = 0; i < consumed.size(); ++i) {
                    var use = consumed.get(i);
                    text.accept("ControlInput" + i, use.id);
                    number.accept("ControlSpent" + i, use.fluid ? -use.amount : use.amount);
                }
            }
            return;
        }
        number.accept("ControlCustomer", customer);
        number.accept("ControlPolicy", policy);
        number.accept("ControlSetting", setting);
        number.accept("ControlRemaining", remaining);
        number.accept("ControlReserved", unshipped);
        number.accept("ControlObserved", observed);
        number.accept("ControlCount", permitted.size());
        int i = 0;
        for (var id : permitted) text.accept("ControlOption" + i++, id);
        number.accept("MeterCount", meters.size());
        i = 0;
        for (var meter : meters) number.accept("MeterPos" + i++, meter);
        number.accept("SupplyCount", sources.size());
        for (i = 0; i < sources.size(); ++i) {
            Supply s = sources.get(i);
            number.accept("SupplyPos" + i, s.pos);
            number.accept("SupplyKey" + i, s.key);
            number.accept("SupplyOpen" + i, s.outstanding);
            number.accept("SupplyStock" + i, s.local);
            number.accept("SupplyLiquid" + i, s.fluid ? 1 : 0);
            text.accept("SupplyProduct" + i, s.product);
        }
    }

    private static int count(ToLongFunction<String> number, String key, int max) {
        return (int) Math.max(0, Math.min(max, number.applyAsLong(key)));
    }

    private static String read(Function<String, String> text, String key) {
        String value = Objects.requireNonNullElse(text.apply(key), "");
        return value.length() <= 192 ? value : "";
    }

    static WorkshopControl load(
            ProcessNode node, ToLongFunction<String> number, Function<String, String> text) {
        long token = number.applyAsLong("ControlToken");
        if (token == 0 && !device(node.machine())) return null;
        var control = new WorkshopControl(node);
        control.token = token;
        control.peer = number.applyAsLong("ControlPeer");
        control.product = read(text, "ControlProduct");
        control.liquid = number.applyAsLong("ControlLiquid") != 0;
        if (!control.controller) {
            control.received = count(number, "ControlFinished", MAX_ORDER);
            control.lastBatch = read(text, "ControlLast");
            if (VALVE.equals(node.machine())) {
                control.utilities.lastDose = read(text, "ControlDose");
                control.utilities.draining = number.applyAsLong("ControlDraining") != 0;
            }
            if (!control.lastBatch.isEmpty()) {
                int total = count(number, "ControlUsed", 10);
                for (int i = 0; i < total; ++i) {
                    long n = number.applyAsLong("ControlSpent" + i);
                    if (n == 0 || n < -8000 || n > 64) continue;
                    control.consumed.add(
                            new Consumption(
                                    read(text, "ControlInput" + i), n < 0, (int) Math.abs(n)));
                }
                // Earlier saves contain only the recipe ID.
                if (control.consumed.isEmpty())
                    control.recordConsumption(Catalog.process(control.lastBatch));
            }
            return control;
        }
        control.customer = number.applyAsLong("ControlCustomer");
        control.policy = count(number, "ControlPolicy", 2);
        control.setting = Math.max(1, count(number, "ControlSetting", MAX_ORDER));
        control.remaining = count(number, "ControlRemaining", MAX_ORDER);
        control.unshipped = count(number, "ControlReserved", MAX_ORDER);
        control.observed = count(number, "ControlObserved", MAX_ORDER * 4);
        int total = count(number, "ControlCount", DispatchMath.MAX_OPTIONS);
        for (int i = 0; i < total; ++i) control.permitted.add(read(text, "ControlOption" + i));
        total = count(number, "MeterCount", MAX_LINKS);
        for (int i = 0; i < total; ++i) control.meters.add(number.applyAsLong("MeterPos" + i));
        total = count(number, "SupplyCount", MAX_LINKS);
        for (int i = 0; i < total; ++i) {
            var supply =
                    new Supply(
                            number.applyAsLong("SupplyPos" + i),
                            number.applyAsLong("SupplyKey" + i),
                            read(text, "SupplyProduct" + i),
                            number.applyAsLong("SupplyLiquid" + i) != 0);
            supply.outstanding = count(number, "SupplyOpen" + i, MAX_ORDER);
            supply.local = count(number, "SupplyStock" + i, MAX_ORDER * 10);
            control.sources.add(supply);
        }
        return control;
    }
}
