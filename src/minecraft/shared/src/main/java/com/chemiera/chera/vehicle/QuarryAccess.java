package com.chemiera.chera.vehicle;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Share the engineering vehicles' ore recognition and loader break events with mine controllers.
 */
public final class QuarryAccess {
    private QuarryAccess() {}

    /** Returns whether a block belongs to the mineable ore families. */
    public static boolean ore(BlockState state) {
        return RigNative.ore(state);
    }

    /** Fires the native permission event for the actual operator before removing an ore block. */
    public static boolean allowed(
            ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        return RigNative.breakAllowed(level, player, pos, state);
    }
}
