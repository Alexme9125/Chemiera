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
        return data.getString(name);
    }

    static long number(CompoundTag data, String name) {
        return data.getLong(name);
    }

    static void liquid(CompoundTag data, String tank, String id, int amount) {
        var payload = new CompoundTag();
        payload.putString("FluidName", id);
        payload.putInt("Amount", amount);
        data.put(key(tank), payload);
    }

    static int volume(CompoundTag data, String tank) {
        return data.getCompound(key(tank)).getInt("Amount");
    }

    private static String key(String tank) {
        return tank.equals("feed")
                ? "mhera_input_fluid"
                : "mhera_"
                        + tank.substring(0, tank.length() - 1)
                        + "_tank_"
                        + tank.charAt(tank.length() - 1);
    }
}
