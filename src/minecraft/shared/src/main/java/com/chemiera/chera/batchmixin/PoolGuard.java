package com.chemiera.chera.batchmixin;

import com.chemiera.chera.previous.OldController;
import com.chemiera.chera.previous.OldLane;
import com.chemiera.chera.previous.OldPool;
import com.machinera.mhera.content.ChemicalPoolLogic.MatchResult;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.machinera.mhera.industrial.ChemicalPoolNode", remap = false)
abstract class PoolGuard implements OldController {
    @Unique private OldPool chera$guard;

    @Shadow
    abstract boolean isHeated();

    @Shadow
    abstract MatchResult evaluateMatch(ChemicalReactionRecipe recipe);

    @Inject(method = "tick", at = @At("HEAD"))
    private void chera$begin(ServerLevel level, CallbackInfo info) {
        if (chera$guard == null) chera$guard = new OldPool((BlockEntity) (Object) this);
        chera$guard.start();
    }

    @Inject(method = "resolveRecipeForChannel", at = @At("HEAD"), cancellable = true)
    private void chera$verify(
            @Coerce Object channel, CallbackInfoReturnable<ChemicalReactionRecipe> info) {
        chera$guard.inspect((OldLane) channel, info, isHeated(), this::evaluateMatch);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void chera$finish(ServerLevel level, CallbackInfo info) {
        chera$guard.end();
    }

    @Override
    public String chera$heldRecipe() {
        return chera$guard == null ? "" : chera$guard.first();
    }

    @Override
    public void chera$releaseBatch() {
        if (chera$guard != null) chera$guard.release();
    }
}
