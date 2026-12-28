package com.chemiera.chera.previous;

import com.chemiera.chera.IndustrialRules;
import com.machinera.mhera.content.ChemicalPoolLogic.MatchResult;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sidecar for old machines only. The original NBT fields remain authoritative on every save. */
public final class OldPool {
    private record Hold(OldLane lane, String id, int progress) {}

    private final List<Hold> holds = new ArrayList<>(2);
    private final List<OldLane> seen = new ArrayList<>(2);
    private final List<String> verified = new ArrayList<>(2);
    private final BlockEntity owner;

    /** Creates a migration guard for one old block entity. */
    public OldPool(BlockEntity owner) {
        this.owner = owner;
    }

    /** Re-check suspended lanes independently. No global disable switch. */
    public void start() {
        holds.clear();
        verified.clear();
        seen.clear();
    }

    /** Never let an automatic lane consume an alternative recipe on the upgrade tick. */
    public void inspect(
            OldLane lane,
            CallbackInfoReturnable<ChemicalReactionRecipe> response,
            boolean heated,
            Function<ChemicalReactionRecipe, MatchResult> evaluate) {
        seen.add(lane);
        int progress = lane.chera$progress();
        String id = progress > 0 ? lane.chera$operation() : lane.chera$selection();
        if (id.isEmpty()) return;
        ChemicalReactionRecipe active = ChemicalReactionRecipes.byId(id);
        // Old controllers forget an automatic job if any feed or output is missing. Keep the
        // original key and progress until this very recipe is ready, or an operator releases it.
        if (active == null
                || active.isHeated() != heated
                || progress > 0 && !evaluate.apply(active).ready()) {
            holds.add(new Hold(lane, id, progress));
            response.setReturnValue(null);
            return;
        }
        if (progress <= 0) return;
        String hint = IndustrialRules.legacyHint(id);
        if (!hint.isEmpty()) {
            // The marker is applied only after both channels have independently been reviewed.
            String marker =
                    "chera_checked_"
                            + id
                            + "_"
                            + Integer.toUnsignedString(active.toString().hashCode(), 16);
            if (!owner.getPersistentData().contains(marker)) {
                lane.chera$restore(id, 0);
                verified.add(marker);
            }
        }
        response.setReturnValue(active);
    }

    /** Undo only the old host's implicit clearing of held jobs. All consumed FE remains spent. */
    public void end() {
        for (var lane : seen)
            if (lane.chera$progress() > 0) {
                String id = lane.chera$operation();
                if (IndustrialRules.legacyHint(id).isEmpty()) continue;
                var recipe = ChemicalReactionRecipes.byId(id);
                if (recipe == null) continue;
                String marker =
                        "chera_checked_"
                                + id
                                + "_"
                                + Integer.toUnsignedString(recipe.toString().hashCode(), 16);
                if (!owner.getPersistentData().contains(marker)) verified.add(marker);
            }
        for (var hold : holds) hold.lane.chera$restore(hold.id, hold.progress);
        if (!verified.isEmpty()) {
            for (String key : verified) owner.getPersistentData().putBoolean(key, true);
            owner.setChanged();
        }
    }

    /** Identifies the first waiting channel without exposing its contents. */
    public String first() {
        return holds.isEmpty() ? "" : holds.get(0).id;
    }

    /** Acknowledge just this channel. An unrelated second lane must keep running. */
    public void release() {
        if (holds.isEmpty()) return;
        holds.remove(0).lane.chera$unlock();
        owner.setChanged();
    }
}
