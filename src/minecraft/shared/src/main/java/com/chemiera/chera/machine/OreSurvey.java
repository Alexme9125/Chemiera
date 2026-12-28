package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.vehicle.QuarryAccess;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Bounded, incremental prospecting. Each chunk resumes at the last actually inspected block. */
final class OreSurvey {
    private static final int BUDGET = 128;
    private static final int LIMIT = 1024;
    private static final int MAX = 4096 * 256;

    private static final class Sector {
        int cursor;
        final Map<String, ArrayList<Integer>> found = new LinkedHashMap<>();
        int count;

        void add(String id, int offset) {
            if (count >= LIMIT) return;
            found.computeIfAbsent(id, k -> new ArrayList<>()).add(offset);
            count++;
        }

        String encode() {
            var b = new StringBuilder().append(cursor);
            for (var e : found.entrySet()) {
                if (e.getValue().isEmpty() || b.length() > 32000) continue;
                b.append(';').append(e.getKey());
                for (int offset : e.getValue()) b.append(',').append(offset);
            }
            return b.toString();
        }

        static Sector decode(String raw) {
            Sector s = new Sector();
            if (raw == null || raw.isEmpty() || raw.length() > 48000) return s;
            try {
                String[] groups = raw.split(";");
                s.cursor = Math.max(0, Math.min(MAX, Integer.parseInt(groups[0])));
                for (int i = 1; i < groups.length && s.count < LIMIT; i++) {
                    String[] values = groups[i].split(",");
                    if (values.length < 2 || values[0].length() > 160) continue;
                    for (int n = 1; n < values.length && s.count < LIMIT; n++) {
                        int index = Integer.parseInt(values[n]);
                        if (index >= 0 && index < s.cursor) s.add(values[0], index);
                    }
                }
            } catch (IllegalArgumentException | IndexOutOfBoundsException badMap) {
                return new Sector();
            }
            return s;
        }
    }

    record Target(int sector, String id, int offset, BlockPos pos) {}

    private final Sector[] sectors = new Sector[9];
    private int next;
    private boolean waiting;

    OreSurvey() {
        reset();
    }

    void reset() {
        for (int i = 0; i < 9; ++i) sectors[i] = new Sector();
    }

    void save(BiConsumer<String, String> text) {
        for (int i = 0; i < 9; i++) text.accept("Survey" + i, sectors[i].encode());
    }

    void load(Function<String, String> text) {
        for (int i = 0; i < 9; i++) sectors[i] = Sector.decode(text.apply("Survey" + i));
    }

    int count() {
        int n = 0;
        for (Sector s : sectors) n += s.count;
        return n;
    }

    boolean waiting() {
        return waiting;
    }

    private static boolean active(int sector, boolean array, int zone) {
        return (sector == 4 || array) && (zone == 0 || sector + 1 == zone);
    }

    private static BlockPos origin(BlockPos machine, int i) {
        return new BlockPos(
                (machine.getX() & ~15) + (i % 3 - 1) * 16,
                machine.getY() - 1,
                (machine.getZ() & ~15) + (i / 3 - 1) * 16);
    }

    private static BlockPos at(BlockPos origin, int index) {
        return origin.offset(index & 15, -(index >>> 8), index >>> 4 & 15);
    }

    static String ore(BlockState state) {
        return QuarryAccess.ore(state)
                ? Chemiera.itemId(new ItemStack(state.getBlock().asItem()))
                : "";
    }

    /** At most 128 positions and one scan charge per tick. Never force an unloaded sector. */
    boolean scan(ServerLevel level, ProcessNode node, boolean array, int zone) {
        waiting = false;
        for (int tries = 0; tries < 9; ++tries) {
            int i = next;
            next = (i + 1) % 9;
            var s = sectors[i];
            if (!active(i, array, zone) || s.cursor >= MAX || s.count >= LIMIT) continue;
            var base = origin(node.getBlockPos(), i);
            if (!level.hasChunkAt(base)) {
                waiting = true;
                continue;
            }
            if (!node.spend(12)) return false;
            for (int n = 0; n < BUDGET && s.cursor < MAX && s.count < LIMIT; ++n) {
                var pos = at(base, s.cursor);
                if (level.isOutsideBuildHeight(pos)) {
                    s.cursor = MAX;
                    break;
                }
                if (level.getWorldBorder().isWithinBounds(pos)) {
                    String id = ore(level.getBlockState(pos));
                    if (!id.isEmpty()) s.add(id, s.cursor);
                }
                s.cursor++;
            }
            return true;
        }
        return false;
    }

    /** Search all surveyed sectors in target order, independent of scan order. */
    Target select(
            ServerLevel level,
            BlockPos machine,
            boolean array,
            int zone,
            List<String> wants,
            String keep) {
        for (String requested : wants) {
            for (int i = 0; i < sectors.length; ++i) {
                if (!active(i, array, zone) || sectors[i].count == 0) continue;
                var base = origin(machine, i);
                if (!level.hasChunkAt(base)) {
                    waiting = true;
                    continue;
                }
                for (var e : sectors[i].found.entrySet()) {
                    String family = Mining.family(e.getKey());
                    if (e.getValue().isEmpty()
                            || family.equals(keep)
                            || !requested.isEmpty() && !requested.equals(family)) continue;
                    var indexes = e.getValue();
                    int offset = indexes.get(indexes.size() - 1);
                    return new Target(i, e.getKey(), offset, at(base, offset));
                }
            }
        }
        return null;
    }

    void forget(Target target) {
        Sector s = sectors[target.sector()];
        var indexes = s.found.get(target.id());
        if (indexes != null && indexes.remove(Integer.valueOf(target.offset()))) {
            s.count--;
            if (indexes.isEmpty()) s.found.remove(target.id());
        }
    }
}
