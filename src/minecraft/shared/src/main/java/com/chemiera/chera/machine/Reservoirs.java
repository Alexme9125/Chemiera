package com.chemiera.chera.machine;

import com.chemiera.chera.data.OilField;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** One dimension's oil-field history, including exhausted deposits and completed bores. */
final class Reservoirs extends FieldStorage {
    final Map<Long, OilField> fields = new TreeMap<>();
    final Set<Long> bores = new TreeSet<>();

    OilField at(ServerLevel level, BlockPos pos) {
        if (!level.dimension().equals(Level.OVERWORLD)) return null;
        long key = OilField.region(pos.getX(), pos.getZ());
        int volume = OilField.initial(level.getSeed(), key);
        return volume == 0 ? null : fields.computeIfAbsent(key, k -> new OilField(volume));
    }

    @Override
    long[] encode() {
        return new ReservoirArchive(fields, bores).encode();
    }

    static Reservoirs decode(long[] a) {
        var archive = ReservoirArchive.decode(a);
        var out = new Reservoirs();
        out.fields.putAll(archive.fields());
        out.bores.addAll(archive.bores());
        return out;
    }
}
