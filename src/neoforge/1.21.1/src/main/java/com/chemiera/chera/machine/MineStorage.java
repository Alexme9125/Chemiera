package com.chemiera.chera.machine;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

abstract class MineStorage extends SavedData {
    abstract long[] encode();

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider registries) {
        t.putLongArray("sectors", encode());
        return t;
    }

    static MineFields data(ServerLevel l) {
        return l.getDataStorage()
                .computeIfAbsent(
                        new Factory<>(
                                MineFields::new,
                                (t, r) -> MineFields.decode(t.getLongArray("sectors"))),
                        "chera_deep_deposits");
    }
}
