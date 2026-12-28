package com.chemiera.chera.machine;

import com.chemiera.chera.data.DeepDeposit;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Dispatches all drilling heads in a sector against one persisted reserve. */
final class MineFields extends MineStorage {
    private record Record(int remaining, long nextPoor) {}

    private final Map<Long, Record> sectors = new TreeMap<>();

    static DeepDeposit at(ServerLevel level, BlockPos pos) {
        if (!level.dimension().equals(Level.OVERWORLD)) return null;
        long key = DeepDeposit.sector(pos.getX(), pos.getZ());
        var field = new DeepDeposit(level.getSeed(), key);
        Record saved = data(level).sectors.get(key);
        if (saved != null) field.restore(saved.remaining(), saved.nextPoor());
        return field;
    }

    /**
     * Check the actual remaining reserve at commit time, including earlier ticks by other heads.
     */
    static boolean extract(ServerLevel level, BlockPos pos, DeepDeposit.Yield expected) {
        DeepDeposit field = at(level, pos);
        if (field == null
                || !field.output().equals(expected)
                || !field.extract(level.getGameTime())) return false;
        MineFields store = data(level);
        store.sectors.put(
                DeepDeposit.sector(pos.getX(), pos.getZ()),
                new Record(field.remaining(), field.nextPoor()));
        store.setDirty();
        return true;
    }

    @Override
    long[] encode() {
        long[] out = new long[sectors.size() * 3];
        int i = 0;
        for (var e : sectors.entrySet()) {
            out[i++] = e.getKey();
            out[i++] = e.getValue().remaining();
            out[i++] = e.getValue().nextPoor();
        }
        return out;
    }

    static MineFields decode(long[] rows) {
        var store = new MineFields();
        for (int i = 0; i + 2 < rows.length; i += 3) {
            store.sectors.put(rows[i], new Record((int) rows[i + 1], rows[i + 2]));
        }
        return store;
    }
}
