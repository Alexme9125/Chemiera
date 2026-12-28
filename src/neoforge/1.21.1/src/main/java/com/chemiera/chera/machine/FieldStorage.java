package com.chemiera.chera.machine;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

abstract class FieldStorage extends SavedData {
    abstract long[] encode();

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider registries) {
        t.putLongArray("fields", encode());
        return t;
    }

    static Reservoirs data(ServerLevel l) {
        return l.getDataStorage()
                .computeIfAbsent(
                        new Factory<>(
                                Reservoirs::new,
                                (t, r) -> Reservoirs.decode(t.getLongArray("fields"))),
                        "chera_reservoirs");
    }
}
