package com.chemiera.chera.batchmixin;

import com.chemiera.chera.IndustrialRules;
import com.chemiera.chera.previous.OldController;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.machinera.mhera.industrial.WorkshopNode", remap = false)
abstract class WorkshopGuard implements OldController {
    @Shadow String lastRecipe;
    @Shadow int progress;
    @Shadow int cycleDuration;

    @Shadow
    abstract void setActive(ServerLevel level, boolean active);

    @Unique private boolean chera$parked;

    // Earlier furnaces meter gas every tick. Stop before heat, fuel and container automation.
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void chera$hold(ServerLevel level, CallbackInfo info) {
        boolean park =
                progress > 0
                        && !lastRecipe.isEmpty()
                        && !IndustrialRules.legacyHint(lastRecipe).isEmpty();
        if (park) {
            setActive(level, false);
            info.cancel();
        }
        chera$parked = park;
    }

    @Override
    public String chera$heldRecipe() {
        return chera$parked ? lastRecipe : "";
    }

    @Override
    public void chera$releaseBatch() {
        if (!chera$parked) return;
        progress = cycleDuration = 0;
        lastRecipe = "";
        chera$parked = false;
        ((BlockEntity) (Object) this).setChanged();
    }
}
