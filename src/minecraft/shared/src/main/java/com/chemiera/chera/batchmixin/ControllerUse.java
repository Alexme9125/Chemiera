package com.chemiera.chera.batchmixin;

import com.chemiera.chera.previous.OldController;
import com.machinera.mhera.access.MachineAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
        targets = {
            "com.machinera.mhera.industrial.ChemicalPoolBlock",
            "com.machinera.mhera.industrial.WorkshopBlock"
        },
        remap = false)
abstract class ControllerUse {
    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void chera$notify(
            Level world,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            Direction side,
            CallbackInfoReturnable<Boolean> response) {
        if (!(player instanceof ServerPlayer server) || !player.getItemInHand(hand).isEmpty())
            return;
        var node = world.getBlockEntity(pos);
        if (!(node instanceof OldController controller)
                || controller.chera$heldRecipe().isEmpty()
                || !MachineAccess.mayConfigure(node, server)) return;
        controller.chera$explain(server, player.isShiftKeyDown());
        if (player.isShiftKeyDown()) response.setReturnValue(true);
    }
}
