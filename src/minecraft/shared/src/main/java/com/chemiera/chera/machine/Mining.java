package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.DeepDeposit;
import com.chemiera.chera.gear.Gear;
import com.chemiera.chera.vehicle.QuarryAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** One mine controller, with a persistent survey map and a shared, location-bound deep deposit. */
final class Mining {
    static final String NAME = "smart_miner";
    static final int MODE = 41, ZONE = 42, STOCK = 43, GATE = 44, RESCAN = 45;
    static final String[] STATUS = {
        "survey", "dig", "offline", "power", "full", "unloaded", "finished", "mud",
        "head", "sample", "waiting", "signal", "stocked", "drill", "denied", "array"
    };
    // aux[0] settings, [1..2] operator, [3] paid deep work, [4] reorder latches, [5] paid digging.
    private static final int DEEP = 1, SAMPLED = 2;
    private static final int SURFACE_CYCLE = 40;
    private static final int SURFACE_FE = 128;
    private final ProcessNode node;
    private final OreSurvey survey = new OreSurvey();
    private int status, units = 1, resource, reserve, cooldown, rate;
    private boolean array, drill;

    Mining(ProcessNode node) {
        this.node = node;
    }

    void save(BiConsumer<String, String> text) {
        survey.save(text);
    }

    void load(Function<String, String> text) {
        survey.load(text);
    }

    private static int tier(String card) {
        return switch (card) {
            case "chera:mine_logic_card" -> 1;
            case "chera:mine_supply_card" -> 2;
            case "chera:mine_dispatch_card" -> 3;
            default -> 0;
        };
    }

    /** Only the drilling mud lane is accessible to automation. Sample items are never consumed. */
    static boolean accepts(int slot, String id) {
        return switch (slot) {
            case 0 -> id.equals("chera:drilling_mud");
            case 1 -> tier(id) > 0;
            case 2, 3, 4, 5 -> !id.isEmpty() && tier(id) == 0 && !id.equals("chera:drilling_mud");
            default -> false;
        };
    }

    static Component label(DeepDeposit.Yield output) {
        return output.pulp()
                ? ProcessMenu.fluidName(output.id())
                : Chemiera.stack(output.id(), 1).getHoverName();
    }

    static void report(ServerLevel level, BlockPos pos, ServerPlayer player) {
        var field = MineFields.at(level, pos);
        if (field == null) {
            Gear.say(player, Component.translatable("info.chera.mine.none"), true);
            return;
        }
        Gear.say(
                player,
                Component.translatable(
                        "info.chera.mine.report",
                        Math.floorDiv(pos.getX(), DeepDeposit.WIDTH),
                        Math.floorDiv(pos.getZ(), DeepDeposit.WIDTH),
                        label(field.output()),
                        field.output().quantity(),
                        Component.translatable(
                                "gui.chera.mine." + (field.remaining() == 0 ? "poor" : "rich")),
                        field.remaining(),
                        field.initial),
                false);
    }

    void bind(ServerLevel level, ServerPlayer player, boolean probe) {
        // Capture the actual operator, not a fake player with world editing privileges.
        var uuid = player.getUUID();
        if (probe || node.aux[1] == 0 && node.aux[2] == 0) {
            node.aux[1] = uuid.getMostSignificantBits();
            node.aux[2] = uuid.getLeastSignificantBits();
            node.setChanged();
        }
        if (probe) {
            if (MineFields.at(level, node.getBlockPos()) != null) node.aux[0] |= SAMPLED;
            report(level, node.getBlockPos(), player);
            readField(level);
        }
    }

    private ServerPlayer operator(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            var uuid = p.getUUID();
            if (uuid.getMostSignificantBits() == node.aux[1]
                    && uuid.getLeastSignificantBits() == node.aux[2]
                    && !p.isSpectator()
                    && p.mayBuild()
                    && p.isAlive()
                    && level.mayInteract(p, node.getBlockPos())) return p;
        }
        return null;
    }

    static int zone(int flags) {
        return flags >>> 2 & 15;
    }

    static int low(int flags) {
        return 8 << Math.min(2, flags >>> 6 & 3);
    }

    static int gate(int flags) {
        return flags >>> 8 & 3;
    }

    // Keep the operator's presets for reinsertion, but never apply an unsupported mode.
    private int activeFlags() {
        int saved = (int) node.aux[0] & 1023;
        return switch (tier(node.itemId(1))) {
            case 3 -> saved;
            case 2 -> saved & (DEEP | SAMPLED | 192);
            default -> saved & (DEEP | SAMPLED);
        };
    }

    int value(int i) {
        return switch (i) {
            case 18 -> status;
            case 19 -> survey.count();
            case 20 -> units;
            case 21 -> resource;
            case 22 -> reserve;
            case 23 -> activeFlags();
            case 24 -> cooldown;
            case 25 -> rate;
            default -> 0;
        };
    }

    boolean control(int button) {
        int card = tier(node.itemId(1));
        int flags = (int) node.aux[0] & 1023;
        switch (button) {
            case MODE -> flags ^= DEEP;
            case ZONE -> {
                if (card < 3) return false;
                flags = flags & ~60 | ((zone(flags) + 1) % 10) << 2;
            }
            case STOCK -> {
                if (card < 2) return false;
                flags = flags & ~192 | (((flags >>> 6 & 3) + 1) % 3) << 6;
                node.aux[4] = 0;
            }
            case GATE -> {
                if (card < 3) return false;
                flags = flags & ~768 | ((gate(flags) + 1) % 4) << 8;
            }
            case RESCAN -> survey.reset();
            default -> {
                return false;
            }
        }
        node.aux[0] = flags;
        node.setChanged();
        return true;
    }

    private DeepDeposit readField(ServerLevel level) {
        var field = (node.aux[0] & SAMPLED) != 0 ? MineFields.at(level, node.getBlockPos()) : null;
        resource = field == null ? 0 : field.resource.ordinal() + 1;
        reserve = field == null ? 0 : field.remaining();
        cooldown =
                field == null
                        ? 0
                        : (int)
                                Math.max(
                                        0, Math.min(32767, field.nextPoor() - level.getGameTime()));
        return field;
    }

    private void structure(ServerLevel level) {
        int installed = 1;
        array = drill = false;
        for (Direction face : Direction.values()) {
            BlockPos pos = node.getBlockPos().relative(face);
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.is(Chemiera.block("survey_array"))) array = true;
            if (state.is(Chemiera.block("deep_drill"))) drill = true;
            if (state.is(Chemiera.block("excavation_unit"))) installed++;
        }
        units = Math.min(4, installed);
        if (tier(node.itemId(1)) == 3 && node.feStored() < 100_000) units = 1;
    }

    // Match raw and processed samples to a real source, never to a fabricated ore output.
    static String family(String id) {
        if (id.isEmpty()) return "";
        String normalized = id.replace(":deepslate_", ":").replace(":raw_", ":");
        if (normalized.endsWith("_ore"))
            normalized = normalized.substring(0, normalized.length() - 4);
        return switch (normalized) {
            case "chera:cobalt_oxide",
                    "chera:cobalt_precipitate",
                    "chera:nickel_ingot",
                    "chera:lean_nickel_pulp",
                    "chera:nickel_copper_concentrate" ->
                    "chera:nickel_copper_sulfide";
            case "chera:gallium_ingot", "chera:aluminium_ingot", "chera:lean_bauxite_pulp" ->
                    "chera:bauxite";
            case "chera:lithium_carbonate", "mhera:lithium_dust" -> "chera:spodumene";
            case "chera:platinum_ingot",
                    "chera:palladium_ingot",
                    "chera:iridium_charge",
                    "mhera:iridium_shard",
                    "chera:lean_pgm_pulp" ->
                    "chera:pgm_pulp";
            case "chera:manganese_ingot" -> "chera:pyrolusite";
            case "minecraft:iron_ingot" -> "minecraft:iron";
            case "minecraft:copper_ingot" -> "minecraft:copper";
            case "minecraft:gold_ingot" -> "minecraft:gold";
            case "mhera:tin_ingot" -> "mhera:tin";
            case "mhera:lead_ingot" -> "mhera:lead";
            case "minecraft:lapis_lazuli" -> "minecraft:lapis";
            default -> normalized;
        };
    }

    private static int count(Container inv, int start, int stop, String id, boolean family) {
        int sum = 0;
        for (int i = start; i < stop; ++i) {
            ItemStack stack = inv.getItem(i);
            String actual = Chemiera.itemId(stack);
            if ((family ? family(actual) : actual).equals(id)) sum += stack.getCount();
        }
        return sum;
    }

    // Explicit physical buffers only. No access to personal chests or remote storage proxies.
    private static int stock(ServerLevel level, BlockPos at, String id, boolean raw) {
        if (!level.hasChunkAt(at)) return 0;
        var state = level.getBlockState(at);
        if (!(state.is(Blocks.BARREL) || state.is(Blocks.HOPPER) || state.is(Blocks.CHEST))
                || !(level.getBlockEntity(at) instanceof Container inv)) return 0;
        return count(inv, 0, inv.getContainerSize(), id, raw);
    }

    // The operator opts in with a dispatch card. A real card in a barrel can then be
    // moved manually or through Computera's normal container.move(from,to,count) call.
    // A missing or ambiguous signal fails closed and cannot override the protected slot.
    private int externalTarget(ServerLevel level) {
        var at = node.getBlockPos().above();
        if (!level.hasChunkAt(at)
                || !level.getBlockState(at).is(Blocks.BARREL)
                || !(level.getBlockEntity(at) instanceof Container barrel)) return -1;
        int target = -1;
        for (int i = 0; i < 4; i++) {
            var stack = barrel.getItem(i);
            if (!stack.is(Chemiera.item("dispatch_card"))) continue;
            if (target != -1 || i == 3 || stack.getCount() != 1) return -1;
            target = i + 2;
        }
        return target;
    }

    private List<String> requests(ServerLevel level, int card, int flags) {
        if (card == 0) return List.of("");
        int external = card == 3 && gate(flags) == 3 ? externalTarget(level) : 0;
        List<String> wants = new ArrayList<>();
        boolean filtered = false;
        for (int slot = 2; slot <= 4; ++slot) {
            if (external != 0 && slot != external) continue;
            String sample = node.itemId(slot);
            if (sample.isEmpty()) continue;
            filtered = true;
            String source = family(sample);
            if (card >= 2) {
                int low = low(flags), high = low * 4;
                int waiting =
                        count(node, 6, 12, source, true)
                                + stock(level, node.getBlockPos().below(), source, true);
                int delivered = stock(level, node.getBlockPos().above(), sample, false);
                int bit = 1 << slot;
                long previous = node.aux[4];
                if (delivered < low && waiting < low) node.aux[4] |= bit;
                if (delivered >= high || waiting >= high) node.aux[4] &= ~bit;
                if (previous != node.aux[4]) node.setChanged();
                if ((node.aux[4] & bit) == 0) continue;
            }
            wants.add(source);
        }
        return filtered || external != 0 ? wants : List.of("");
    }

    void tick(ServerLevel level) {
        int flags = value(23);
        int card = tier(node.itemId(1));
        int gate = gate(flags);
        boolean signal = level.hasNeighborSignal(node.getBlockPos());
        int slot = gate == 3 ? externalTarget(level) : -1;
        rate = 0;
        if ((gate == 0 && signal)
                || (gate == 1 && !signal)
                || (gate == 3 && (signal || slot < 2 || node.getItem(slot).isEmpty()))) {
            show(11, false);
            return;
        }
        structure(level);
        if ((flags & DEEP) != 0) deep(level, card, flags);
        else local(level, card, flags);
    }

    private void show(int message, boolean active) {
        status = message;
        boolean deep = (node.aux[0] & DEEP) != 0;
        node.display(
                (int) node.aux[deep ? 3 : 5], deep ? DeepDeposit.CYCLE : SURFACE_CYCLE, "", active);
    }

    private void deep(ServerLevel level, int card, int flags) {
        var field = readField(level);
        if (field == null) {
            show(9, false);
            return;
        }
        if (!drill) {
            show(8, false);
            return;
        }
        if (!node.itemId(0).equals("chera:drilling_mud")) {
            show(7, false);
            return;
        }
        var output = field.output();
        String source = family(output.id());
        var wants = requests(level, card, flags);
        if (family(node.itemId(5)).equals(source)
                || !wants.contains("") && !wants.contains(source)) {
            show(12, false);
            return;
        }
        if (output.pulp()
                ? node.outputRoom(output.id()) < output.quantity()
                : fit(List.of(Chemiera.stack(output.id(), output.quantity()))) == null) {
            show(4, false);
            return;
        }
        int remaining =
                DeepDeposit.CYCLE - (int) Math.max(0, Math.min(node.aux[3], DeepDeposit.CYCLE));
        if (cooldown > (remaining + units - 1) / units) {
            show(10, false);
            return;
        }
        int work = Math.min(remaining, units);
        if (!node.spend(work * DeepDeposit.POWER)) {
            show(3, false);
            return;
        }
        node.aux[3] = DeepDeposit.CYCLE - remaining + work;
        rate = work * DeepDeposit.POWER;
        if (remaining <= work) {
            List<ItemStack> out =
                    output.pulp()
                            ? null
                            : fit(List.of(Chemiera.stack(output.id(), output.quantity())));
            if (!MineFields.extract(level, node.getBlockPos(), output)) {
                show(10, false);
                return;
            }
            node.removeItem(0, 1);
            if (output.pulp()) node.fillOutput(output.id(), output.quantity());
            else store(out);
            node.aux[3] = 0;
            node.setChanged();
            readField(level);
        }
        show(13, true);
    }

    private void local(ServerLevel level, int card, int flags) {
        int zone = card == 3 ? zone(flags) : 0;
        if (zone != 0 && zone != 5 && !array) {
            show(15, false);
            return;
        }
        ServerPlayer player = operator(level);
        if (player == null) {
            show(2, false);
            return;
        }
        boolean scanning = survey.scan(level, node, array, zone);
        if (scanning) rate += 12;
        var wants = requests(level, card, flags);
        var target =
                survey.select(
                        level, node.getBlockPos(), array, zone, wants, family(node.itemId(5)));
        if (target == null) {
            show(
                    scanning
                            ? 0
                            : node.feStored() < 12
                                    ? 3
                                    : wants.isEmpty() ? 12 : survey.waiting() ? 5 : 6,
                    scanning);
            return;
        }
        int work =
                Math.min(
                        units,
                        SURFACE_CYCLE - (int) Math.max(0, Math.min(node.aux[5], SURFACE_CYCLE)));
        if (!node.spend(work * SURFACE_FE)) {
            show(3, scanning);
            return;
        }
        rate += work * SURFACE_FE;
        node.aux[5] = Math.min(SURFACE_CYCLE, Math.max(0, node.aux[5]) + work);
        if (node.aux[5] < SURFACE_CYCLE) {
            show(1, true);
            return;
        }
        int result = dig(level, player, target);
        if (result != 4 && result != 5) {
            survey.forget(target);
            node.aux[5] = 0;
            node.setChanged();
        }
        show(result, result == 1 || scanning);
    }

    private int dig(ServerLevel level, ServerPlayer player, OreSurvey.Target target) {
        BlockPos at = target.pos();
        if (!level.hasChunkAt(at)) return 5;
        if (!level.isInWorldBounds(at)
                || !level.getWorldBorder().isWithinBounds(at)
                || !level.mayInteract(player, at)
                || level.getBlockEntity(at) != null) return 14;
        var state = level.getBlockState(at);
        if (!state.getFluidState().isEmpty()
                || state.getDestroySpeed(level, at) < 0
                || !target.id().equals(OreSurvey.ore(state))) return 14;
        var drops =
                Block.getDrops(
                        state, level, at, null, player, new ItemStack(Items.NETHERITE_PICKAXE));
        if (drops.isEmpty()) return 14;
        if (fit(drops) == null) return 4;
        if (!QuarryAccess.allowed(level, player, at, state)
                || node.isRemoved()
                || !level.hasChunkAt(at)
                || level.getBlockState(at) != state
                || !level.mayInteract(player, at)
                || level.getBlockEntity(at) != null) return 14;
        var next = fit(drops);
        if (next == null) return 4;
        if (!level.removeBlock(at, false)) return 14;
        store(next);
        return 1;
    }

    /** Stage all drops on copies before mutating either the world or the finite field. */
    private List<ItemStack> fit(List<ItemStack> drops) {
        var out = new ArrayList<ItemStack>(6);
        for (int i = 6; i < 12; i++) out.add(node.getItem(i).copy());
        for (var sample : drops) {
            if (sample.isEmpty()) return null;
            int n = sample.getCount();
            for (var here : out) {
                if (!MachineHost.same(here, sample)) continue;
                int add = Math.min(n, here.getMaxStackSize() - here.getCount());
                here.grow(add);
                n -= add;
            }
            for (int i = 0; i < out.size() && n > 0; ++i) {
                if (!out.get(i).isEmpty()) continue;
                int add = Math.min(n, sample.getMaxStackSize());
                ItemStack copy = sample.copy();
                copy.setCount(add);
                out.set(i, copy);
                n -= add;
            }
            if (n > 0) return null;
        }
        return out;
    }

    private void store(List<ItemStack> out) {
        for (int i = 0; i < out.size(); i++) node.inventory.set(6 + i, out.get(i));
        node.setChanged();
    }
}
