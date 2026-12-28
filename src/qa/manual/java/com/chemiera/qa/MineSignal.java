package com.chemiera.qa;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;

/** Physical control is also available without an external computer. */
final class MineSignal {
    private MineSignal() {}

    static void select(ServerLevel level, BlockPos position, Container barrel) {
        barrel.setItem(0, barrel.removeItem(3, 1));
    }
}
