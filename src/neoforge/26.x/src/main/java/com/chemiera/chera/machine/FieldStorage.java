package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

abstract class FieldStorage extends SavedData {
    abstract long[] encode();

    private static final SavedDataType<Reservoirs> TYPE =
            new SavedDataType<>(
                    Chemiera.id("reservoirs"),
                    l -> new Reservoirs(),
                    l ->
                            CompoundTag.CODEC.xmap(
                                    t -> Reservoirs.decode(t.getLongArray("fields").orElseThrow()),
                                    f -> {
                                        CompoundTag t = new CompoundTag();
                                        t.putLongArray("fields", f.encode());
                                        return t;
                                    }));

    static Reservoirs data(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(TYPE);
    }
}
