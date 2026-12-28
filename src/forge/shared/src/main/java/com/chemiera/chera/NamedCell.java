package com.chemiera.chera;

import com.machinera.mhera.logistics.CellPlatform;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

final class NamedCell extends Item {
    NamedCell(Properties p) {
        super(p);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, CompoundTag tag) {
        return CellPlatform.createFluidCapability(stack);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return CellPlatform.hasEncodedFluid(stack) ? 1 : super.getMaxStackSize(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getPlayer() == null) return InteractionResult.PASS;
        if (ctx.getLevel() instanceof net.minecraft.server.level.ServerLevel level) {
            return com.machinera.mhera.logistics.CellItem.interactWithBlock(
                            level,
                            ctx.getClickedPos(),
                            ctx.getClickedFace(),
                            ctx.getPlayer(),
                            ctx.getHand())
                    ? InteractionResult.CONSUME
                    : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }
}
