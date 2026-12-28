package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

abstract class MineStorage extends SavedData {
    abstract long[] encode();

    private static final SavedDataType<MineFields> TYPE =
            new SavedDataType<>(
                    Chemiera.id("deep_deposits"),
                    l -> new MineFields(),
                    l ->
                            CompoundTag.CODEC.xmap(
                                    t -> MineFields.decode(t.getLongArray("sectors").orElseThrow()),
                                    f -> {
                                        CompoundTag t = new CompoundTag();
                                        t.putLongArray("sectors", f.encode());
                                        return t;
                                    }));

    static MineFields data(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(TYPE);
    }
}
