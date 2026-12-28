package com.chemiera.chera.machine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

abstract class FieldStorage extends SavedData {
    abstract long[] encode();

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putLongArray("fields", encode());
        return t;
    }

    static Reservoirs data(ServerLevel l) {
        return l.getDataStorage()
                .computeIfAbsent(
                        t -> Reservoirs.decode(t.getLongArray("fields")),
                        Reservoirs::new,
                        "chera_reservoirs");
    }
}
