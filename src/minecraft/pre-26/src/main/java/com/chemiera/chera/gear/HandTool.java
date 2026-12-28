package com.chemiera.chera.gear;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class HandTool extends Item {
    private final String path;

    HandTool(String path, Properties p) {
        super(p);
        this.path = path;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p) Gear.operate(p, Gear.server(p), path, stack);
        return InteractionResultHolder.success(stack);
    }
}
