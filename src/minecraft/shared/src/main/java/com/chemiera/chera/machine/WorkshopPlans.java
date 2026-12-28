package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.gear.Gear;
import com.chemiera.chera.vehicle.Fleet;
import com.machinera.mhera.access.MachineAccess;
import com.machinera.mhera.content.TransportSpec;
import com.machinera.mhera.logistics.TransportBlock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Survey two corners and erect the same workshop from real, empty blocks at another site. */
final class WorkshopPlans {
    private WorkshopPlans() {}

    private static final String DESIGN = "plant_layout";
    private static final String CORNER = "plant_corner";
    private static final String RESET = "plant_erase";
    private static final int LIMIT = 192;
    private static final int ENERGY = 400;
    private static final Set<String> LOCAL_SETTINGS =
            Set.of("power_cabinet", "field_meter", "service_station", "metering_valve");
    private static final Set<String> CABLES =
            Set.of(
                    "insulated_tin_cable",
                    "insulated_copper_cable",
                    "insulated_gold_cable",
                    "double_insulated_gold_cable",
                    "insulated_iron_cable",
                    "double_insulated_iron_cable",
                    "triple_insulated_iron_cable",
                    "glass_fibre_cable",
                    "uhv_cable");

    private record Piece(
            int x, int y, int z, String id, Direction face, String recipe, int options) {
        BlockPos position(BlockPos at) {
            return at.offset(x, y, z);
        }

        BlockState state() {
            var base = Chemiera.block(id).defaultBlockState();
            var property = BlockStateProperties.HORIZONTAL_FACING;
            return base.hasProperty(property) ? base.setValue(property, face) : base;
        }

        String encode() {
            return x
                    + ","
                    + y
                    + ","
                    + z
                    + ","
                    + id
                    + ","
                    + face.name()
                    + ","
                    + recipe
                    + ","
                    + options;
        }
    }

    private static void say(ServerPlayer player, String key, Object... args) {
        Gear.say(player, Component.translatable("info.chera.plan." + key, args), false);
    }

    static void mode(ServerPlayer player, ItemStack stack) {
        if (player.isShiftKeyDown()) {
            if (Gear.number(stack, RESET) == 0) {
                Gear.putNumber(stack, RESET, 1);
                say(player, "confirm");
            } else {
                Gear.putNumber(stack, RESET, 0);
                Gear.putText(stack, DESIGN, "");
                Gear.putText(stack, CORNER, "");
                say(player, "reset");
            }
            return;
        }
        Gear.putNumber(stack, RESET, 0);
        var plan = decode(Gear.text(stack, DESIGN));
        if (plan.isEmpty()) say(player, "help");
        else bill(player, plan);
    }

    private static boolean permitted(String id) {
        if (id.startsWith("chera:")) {
            var entry = Catalog.entry(id.substring(6));
            return entry != null
                    && (entry.kind().equals("machine") || entry.kind().equals("block"));
        }
        if (!id.startsWith("mhera:")) return false;
        String key = id.substring(6);
        return CABLES.contains(key) || TransportSpec.DEVICES.containsKey(key);
    }

    private static boolean small(int value) {
        return value >= -7 && value <= 7;
    }

    // Item custom data is untrusted. Never instantiate a saved block entity or read arbitrary NBT.
    private static List<Piece> decode(String data) {
        if (data == null || data.isEmpty() || data.length() > 24000) return List.of();
        var pieces = new ArrayList<Piece>();
        var positions = new HashSet<BlockPos>();
        try {
            for (String row : data.split(";")) {
                String[] p = row.split(",", -1);
                if (p.length != 7
                        || pieces.size() == LIMIT
                        || !permitted(p[3])
                        || p[5].length() > 160
                        || !p[5].matches("[a-z0-9_./:-]*")) return List.of();
                var item =
                        new Piece(
                                Integer.parseInt(p[0]),
                                Integer.parseInt(p[1]),
                                Integer.parseInt(p[2]),
                                p[3],
                                Direction.valueOf(p[4]),
                                p[5],
                                Integer.parseInt(p[6]));
                if (!small(item.x)
                        || !small(item.y)
                        || !small(item.z)
                        || item.face.getStepY() != 0
                        || !positions.add(item.position(BlockPos.ZERO))) return List.of();
                var block = Chemiera.block(item.id);
                if (block == Blocks.AIR || block.asItem() != Chemiera.item(item.id))
                    return List.of();
                pieces.add(item);
            }
        } catch (IllegalArgumentException e) {
            return List.of();
        }
        return positions.contains(BlockPos.ZERO) ? pieces : List.of();
    }

    private static boolean ready(ServerLevel level, BlockPos at, ServerPlayer player) {
        return level.isInWorldBounds(at)
                && level.hasChunkAt(at)
                && level.getWorldBorder().isWithinBounds(at)
                && level.mayInteract(player, at)
                && player.distanceToSqr(at.getX() + .5, at.getY() + .5, at.getZ() + .5) <= 64;
    }

    static void use(ProcessNode node, ServerLevel level, ServerPlayer player, ItemStack stack) {
        if (stack.getCount() != 1) return;
        Gear.putNumber(stack, RESET, 0);
        var data = Gear.text(stack, DESIGN);
        if (data.isEmpty()) {
            capture(node.getBlockPos(), level, player, stack);
            return;
        }
        var pieces = decode(data);
        if (pieces.isEmpty()) {
            say(player, "invalid");
            return;
        }
        build(node, level, player, pieces);
    }

    private static void capture(
            BlockPos corner, ServerLevel level, ServerPlayer player, ItemStack stack) {
        String dimension = level.dimension().toString();
        if (!Gear.text(stack, CORNER).equals(dimension)) {
            Gear.putText(stack, CORNER, dimension);
            Gear.putNumber(stack, "plant_x", corner.getX());
            Gear.putNumber(stack, "plant_y", corner.getY());
            Gear.putNumber(stack, "plant_z", corner.getZ());
            say(player, "corner", corner.toShortString());
            return;
        }
        BlockPos origin =
                new BlockPos(
                        Gear.number(stack, "plant_x"),
                        Gear.number(stack, "plant_y"),
                        Gear.number(stack, "plant_z"));
        int dx = corner.getX() - origin.getX(),
                dy = corner.getY() - origin.getY(),
                dz = corner.getZ() - origin.getZ();
        if (!small(dx)
                || !small(dy)
                || !small(dz)
                || !ready(level, origin, player)
                || !(level.getBlockEntity(origin) instanceof ProcessNode)) {
            say(player, "range");
            return;
        }
        StringBuilder data = new StringBuilder();
        List<Piece> plan = new ArrayList<>();
        for (int y = Math.min(0, dy); y <= Math.max(0, dy); y++)
            for (int z = Math.min(0, dz); z <= Math.max(0, dz); z++)
                for (int x = Math.min(0, dx); x <= Math.max(0, dx); x++) {
                    BlockPos at = origin.offset(x, y, z);
                    if (!ready(level, at, player)) {
                        say(player, "range");
                        return;
                    }
                    var state = level.getBlockState(at);
                    if (state.isAir()) continue;
                    String id = Chemiera.itemId(new ItemStack(state.getBlock().asItem()));
                    if (!permitted(id) || !state.is(Chemiera.block(id))) continue;
                    Direction facing =
                            state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                                    ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                                    : Direction.NORTH;
                    String recipe = "";
                    int options = 0;
                    if (level.getBlockEntity(at) instanceof ProcessNode machine) {
                        if (!MachineAccess.mayConfigure(machine, player)
                                || machine.recoveringProfile()
                                || machine.machine().contains(":")) {
                            say(player, "blocked", at.toShortString());
                            return;
                        }
                        recipe = machine.selectedProcessId();
                        if (LOCAL_SETTINGS.contains(machine.machine())) {
                            options =
                                    (int)
                                            ((machine.aux[0] & 3)
                                                    | (machine.aux[1] & 7) << 2
                                                    | (machine.aux[2] & 255) << 5
                                                    | (machine.aux[3] & 4095) << 13
                                                    | (machine.aux[4] & 3) << 25);
                        } else
                            options =
                                    machine.mining == null
                                            ? machine.value(9) | machine.value(10) << 2
                                            : machine.value(23) & ~2;
                    }
                    Piece piece = new Piece(x, y, z, id, facing, recipe, options);
                    data.append(piece.encode()).append(';');
                    plan.add(piece);
                    if (plan.size() > LIMIT || data.length() > 24000) {
                        say(player, "range");
                        return;
                    }
                }
        if (decode(data.toString()).isEmpty()) {
            say(player, "invalid");
            return;
        }
        Gear.putText(stack, DESIGN, data.toString());
        Gear.putText(stack, CORNER, "");
        say(player, "saved", plan.size());
        bill(player, plan);
    }

    private static Map<String, Integer> costs(List<Piece> plan) {
        var totals = new LinkedHashMap<String, Integer>();
        for (Piece p : plan) totals.merge(p.id, 1, Integer::sum);
        return totals;
    }

    private static void bill(ServerPlayer player, List<Piece> plan) {
        var summary = Component.empty();
        boolean first = true;
        for (var e : costs(plan).entrySet()) {
            if (!first) summary.append(", ");
            first = false;
            summary.append(Chemiera.block(e.getKey()).getName()).append(" ×" + e.getValue());
        }
        say(player, "bill", summary);
    }

    private static int available(ServerPlayer player, Block block, boolean take) {
        ItemStack plain = new ItemStack(block.asItem());
        int amount = 0;
        for (int i = 0; i < 36; ++i) {
            ItemStack here = player.getInventory().getItem(i);
            if (!MachineHost.same(plain, here)) continue;
            amount += here.getCount();
            if (take) {
                here.shrink(1);
                player.getInventory().setChanged();
                return 1;
            }
        }
        return amount;
    }

    private static void build(
            ProcessNode anchor, ServerLevel level, ServerPlayer player, List<Piece> plan) {
        var origin = anchor.getBlockPos();
        var pending = new ArrayList<Piece>();
        Piece first = null;
        for (Piece p : plan) {
            BlockPos at = p.position(origin);
            if (!ready(level, at, player)) {
                say(player, "range");
                return;
            }
            BlockState old = level.getBlockState(at);
            if (at.equals(origin)) {
                if (!old.is(Chemiera.block(p.id))) {
                    say(player, "anchor", Chemiera.block(p.id).getName());
                    return;
                }
                first = p;
            }
            if (old.is(Chemiera.block(p.id))) continue;
            if (!old.isAir()
                    || !p.state().canSurvive(level, at)
                    || !level.isUnobstructed(p.state(), at, CollisionContext.empty())) {
                say(player, "blocked", at.toShortString());
                return;
            }
            pending.add(p);
        }
        if (first == null || anchor.reserved()) {
            say(player, "invalid");
            return;
        }
        if (!player.isCreative()) {
            boolean shortfall = false;
            for (var e : costs(pending).entrySet()) {
                Block block = Chemiera.block(e.getKey());
                int needed = e.getValue() - available(player, block, false);
                if (needed > 0) {
                    say(player, "short", block.getName(), needed);
                    shortfall = true;
                }
            }
            int fee = pending.size() * ENERGY;
            if (anchor.feStored() < fee) {
                say(player, "energy", fee);
                shortfall = true;
            }
            if (shortfall) return;
        }
        int placed = 0;
        for (Piece p : pending) {
            BlockPos at = p.position(origin);
            if (anchor.isRemoved()
                    || !ready(level, at, player)
                    || !level.getBlockState(at).isAir()
                    || !player.isCreative()
                            && (anchor.feStored() < ENERGY
                                    || available(player, Chemiera.block(p.id), false) == 0)
                    || !Fleet.place(level, player, at, p.state())) {
                say(player, "blocked", at.toShortString());
                return;
            }
            if (!player.isCreative()) {
                available(player, Chemiera.block(p.id), true);
                anchor.spend(ENERGY);
            }
            if (level.getBlockEntity(at) instanceof ProcessNode machine)
                configure(machine, p, player);
            TransportBlock.refreshConnections(level, at);
            placed++;
        }
        configure(anchor, first, player);
        say(player, "done", placed);
    }

    private static void configure(ProcessNode machine, Piece piece, ServerPlayer player) {
        if (machine.reserved() || !MachineAccess.mayConfigure(machine, player)) return;
        if (LOCAL_SETTINGS.contains(machine.machine())) {
            machine.aux[0] = piece.options & 3;
            machine.aux[1] = piece.options >>> 2 & 7;
            machine.aux[2] = piece.options >>> 5 & 255;
            machine.aux[3] = piece.options >>> 13 & 4095;
            machine.aux[4] = piece.options >>> 25 & 3;
            machine.setChanged();
            return;
        }
        if (machine.mining != null) {
            // Keep the destination's core survey, operator, map and extraction history local.
            machine.aux[0] = (machine.aux[0] & 2) | (piece.options & 1021);
            machine.setChanged();
            return;
        }
        if (!machine.selectProcess(piece.recipe)) {
            say(player, "recipe", machine.getBlockPos().toShortString());
            return;
        }
        if (machine.machineLayout().controls()) {
            for (int i = 0; i < 2; i++) {
                int steps =
                        Math.floorMod((piece.options >>> (i * 2) & 3) - machine.value(9 + i), 4);
                for (int j = 0; j < steps; j++) machine.control(4 + i);
            }
        }
    }
}
