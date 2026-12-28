package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.api.RecoveryRule;
import com.chemiera.chera.data.OilField;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Multiblock blueprint and field operations, authoritative on the server. */
public final class Plant {
    public static final String[] STATUS = {
        "",
        "dry",
        "rig",
        "ready",
        "drill",
        "drilling",
        "site",
        "empty",
        "full",
        "power",
        "producing",
        "treat",
        "used",
        "busy",
        "inject",
        "restored"
    };
    private static final String CRUDE = "chera:crude_oil";

    private Plant() {}

    /** A world-aligned placement in the controller's structure. */
    public record Piece(BlockPos pos, String block) {}

    /** Excludes the controller. All input, power and access faces at its front stay open. */
    public static List<Piece> plan(ProcessNode node) {
        BlockPos p = node.getBlockPos();
        var back =
                node.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
        var side = back.getClockWise();
        List<Piece> list = new ArrayList<>();
        switch (node.machine()) {
            case "drilling_rig" -> {
                for (int x : new int[] {-1, 1})
                    for (int z : new int[] {0, 2})
                        for (int y = 0; y <= 3; y++)
                            list.add(
                                    new Piece(
                                            p.relative(back, z).relative(side, x).above(y),
                                            "casing"));
                for (int z = 0; z < 3; z++)
                    list.add(new Piece(p.relative(back, z).above(3), "tower_segment"));
                for (int x : new int[] {-1, 1})
                    list.add(new Piece(p.relative(back).relative(side, x).above(3), "casing"));
            }
            case "distillation_tower", "vacuum_still" -> {
                int height = node.machine().equals("distillation_tower") ? 4 : 2;
                for (int i = 1; i <= height; i++) list.add(new Piece(p.above(i), "tower_segment"));
                list.add(new Piece(p.above(height + 1), "condenser"));
            }
            case "molten_electrolyzer", "catalytic_pool" -> {
                for (int x : new int[] {-1, 1}) {
                    list.add(new Piece(p.relative(side, x), "casing"));
                    list.add(
                            new Piece(
                                    p.relative(side, x).above(),
                                    node.machine().equals("catalytic_pool")
                                            ? "reaction_chamber"
                                            : "electrode_block"));
                }
                list.add(new Piece(p.above(), "casing"));
            }
        }
        return List.copyOf(list);
    }

    /** Checks only loaded chunks; returns zero if a required structure is missing. */
    public static int factor(ProcessNode node, ServerLevel level) {
        String type = node.machine();
        boolean required = type.equals("drilling_rig") || type.equals("distillation_tower");
        List<Piece> blocks = plan(node);
        if (blocks.isEmpty()) return 1;
        for (var b : blocks)
            if (!level.hasChunkAt(b.pos())
                    || !level.getBlockState(b.pos()).is(Chemiera.block(b.block())))
                return required ? 0 : 1;
        return required ? 1 : 3;
    }

    /** Geological survey independent of the visible terrain, compatible with existing worlds. */
    public static Component survey(ServerLevel level, BlockPos pos) {
        var field = FieldStorage.data(level).at(level, pos);
        if (field == null) {
            if (level.dimension().equals(Level.OVERWORLD))
                for (int r = 1; r <= 5; r++)
                    for (int x = -r; x <= r; x++)
                        for (int z = -r; z <= r; z++) {
                            if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
                            int cx = (pos.getX() >> 7) + x, cz = (pos.getZ() >> 7) + z;
                            if (OilField.initial(level.getSeed(), OilField.key(cx, cz)) > 0)
                                return Component.translatable(
                                        "info.chera.search", cx * 128 + 64, cz * 128 + 64);
                        }
            return Component.translatable("gui.chera.oil.dry");
        }
        var methods = Component.empty();
        var available =
                Gameplay.current().recovery().values().stream()
                        .filter(rule -> !field.spent(rule.id()))
                        .sorted(RecoveryRule.ORDER)
                        .toList();
        if (available.isEmpty()) methods.append("—");
        // Keep the survey text within vanilla component limits even for large packs.
        for (int i = 0; i < Math.min(available.size(), 8); i++) {
            RecoveryRule method = available.get(i);
            int bit = RecoveryRule.legacyBit(method.id());
            if (bit == 0) methods.append(method.id());
            else methods.append(Component.translatable("info.chera.method." + bit));
            methods.append(" (" + method.percent() + "%) ");
        }
        if (available.size() > 8) methods.append("+" + (available.size() - 8));
        return Component.translatable(
                "info.chera.survey", field.remaining(), field.rate(), methods);
    }

    private static boolean show(ProcessNode node, int n, int ticks, String status, boolean active) {
        node.display(n, ticks, status, active);
        if (active) node.setChanged();
        return true;
    }

    private static int find(ProcessNode n, String id, int count) {
        for (int i = 0; i < 2; i++)
            if (id.equals(n.itemId(i)) && n.getItem(i).getCount() >= count) return i;
        return -1;
    }

    /** Consumes drill supplies only when a bore is finished, and chemicals only on recovery. */
    public static boolean tick(ProcessNode node, ServerLevel level) {
        var p = node.getBlockPos();
        var s = FieldStorage.data(level);
        var field = s.at(level, p);
        if (field == null) return show(node, 0, 1, "dry", false);
        var rules = Gameplay.current().recovery().values();
        if (field.depleted(rules)) return show(node, 0, 1, "empty", false);
        long bore = p.asLong(), now = level.getGameTime();
        long[] state = node.aux;
        if (node.machine().equals("drilling_rig")) {
            if (s.bores.contains(bore)) return show(node, 1, 1, "ready", false);
            if ((now & 15) == 0 || state[1] == 0) state[1] = factor(node, level) > 0 ? 1 : -1;
            if (state[1] < 0) return show(node, 0, 1, "rig", false);
            int pipe = find(node, "mhera:mining_pipe", 8),
                    mud = find(node, "chera:drilling_mud", 1);
            if (pipe < 0 || mud < 0) return show(node, (int) state[0], 600, "drill", false);
            if (!node.spend(96)) return show(node, (int) state[0], 600, "power", false);
            if (++state[0] >= 600) {
                if (factor(node, level) == 0) {
                    state[0] = 599;
                    state[1] = -1;
                    return show(node, 599, 600, "rig", false);
                }
                node.removeItem(pipe, 8);
                node.removeItem(mud, 1);
                s.bores.add(bore);
                s.setDirty();
                state[0] = 0;
                node.setChanged();
                return show(node, 1, 1, "ready", false);
            }
            return show(node, (int) state[0], 600, "drilling", true);
        }
        if (!s.bores.contains(bore)) return show(node, 0, 1, "site", false);
        if (field.remaining() > 0) {
            if (node.outputRoom(CRUDE) <= 0) return show(node, 0, 1, "full", false);
            if (node.feStored() < 64) return show(node, 0, 1, "power", false);
            int rate = Math.max(1, (field.rate() + 19) / 20);
            int n = field.take(now, Math.min(rate, node.outputRoom(CRUDE)));
            if (n > 0) {
                node.spend(64);
                node.fillOutput(CRUDE, n);
                s.setDirty();
                state[2] = 0;
                state[3] = 0;
                state[4] = 0;
            }
            return show(node, field.remaining() / 1000, field.tranche() / 1000, "producing", n > 0);
        }
        if (FieldRules.treat(node, field)) s.setDirty();
        return true;
    }
}
