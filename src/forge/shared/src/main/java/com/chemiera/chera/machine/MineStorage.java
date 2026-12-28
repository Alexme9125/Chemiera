package com.chemiera.chera.machine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

abstract class MineStorage extends SavedData {
    abstract long[] encode();

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putLongArray("sectors", encode());
        return t;
    }

    static MineFields data(ServerLevel l) {
        return l.getDataStorage()
                .computeIfAbsent(
                        t -> MineFields.decode(t.getLongArray("sectors")),
                        MineFields::new,
                        "chera_deep_deposits");
    }
}
