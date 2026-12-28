package com.chemiera.chera.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

abstract class ProcessBlockBase extends Block {
    ProcessBlockBase(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        return Instruments.useController(level, pos, player, hand, hit.getDirection())
                ? InteractionResult.sidedSuccess(level.isClientSide)
                : InteractionResult.PASS;
    }

    @Override
    public void onRemove(
            BlockState old, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!old.is(next.getBlock())
                && !level.isClientSide
                && level.getBlockEntity(pos) instanceof ProcessNode node) {
            Containers.dropContents(level, pos, node);
            node.clearContent();
        }
        super.onRemove(old, level, pos, next, moving);
    }
}
