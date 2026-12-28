package com.chemiera.chera.batchmixin;

import com.chemiera.chera.previous.OldLane;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "com.machinera.mhera.industrial.ChemicalPoolNode$Channel", remap = false)
abstract class ChannelAccess implements OldLane {
    @Shadow String selectedRecipeId;
    @Shadow String activeRecipeId;
    @Shadow int progress;
    @Shadow int duration;

    @Override
    public String chera$selection() {
        return selectedRecipeId;
    }

    @Override
    public String chera$operation() {
        return activeRecipeId;
    }

    @Override
    public int chera$progress() {
        return progress;
    }

    @Override
    public void chera$restore(String id, int ticks) {
        activeRecipeId = id;
        progress = ticks;
    }

    @Override
    public void chera$unlock() {
        activeRecipeId = selectedRecipeId = "";
        progress = duration = 0;
    }
}
