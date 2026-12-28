package com.chemiera.qa;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Reads and restores the real platform save format in an isolated GameTest world. */
final class MigrationStore {
    private MigrationStore() {}

    static CompoundTag save(ServerLevel level, BlockEntity machine) {
        return machine.saveWithFullMetadata(level.registryAccess());
    }

    static BlockEntity restore(ServerLevel level, BlockEntity previous, CompoundTag data) {
        var pos = previous.getBlockPos();
        var machine =
                BlockEntity.loadStatic(pos, previous.getBlockState(), data, level.registryAccess());
        if (machine == null) throw new IllegalStateException("Missing machine after NBT roundtrip");
        level.removeBlockEntity(pos);
        level.setBlockEntity(machine);
        return machine;
    }

    static String text(CompoundTag data, String name) {
        return data.getStringOr(name, "");
    }

    static long number(CompoundTag data, String name) {
        return data.getLongOr(name, 0L);
    }

    static void liquid(CompoundTag data, String tank, String id, int amount) {
        String prefix =
                tank.equals("feed")
                        ? "mhera_input_"
                        : "mhera_" + tank.substring(0, tank.length() - 1) + "_";
        String suffix = tank.equals("feed") ? "" : "_" + tank.charAt(tank.length() - 1);
        data.putString(prefix + "fluid" + suffix, id);
        data.putInt(prefix + "amount" + suffix, amount);
    }

    static int volume(CompoundTag data, String tank) {
        String key =
                tank.equals("feed")
                        ? "mhera_input_amount"
                        : "mhera_"
                                + tank.substring(0, tank.length() - 1)
                                + "_amount_"
                                + tank.charAt(tank.length() - 1);
        return data.getIntOr(key, 0);
    }
}
