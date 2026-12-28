package com.chemiera.chera.previous;

import com.chemiera.chera.IndustrialRules;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Operator access for an existing pre-revision Machinera controller. */
public interface OldController {
    /** Held recipe id, or an empty key when every channel is available. */
    String chera$heldRecipe();

    /** Discards only the prior progress, without moving the visible inventory. */
    void chera$releaseBatch();

    /**
     * The original controller checks block access. This call is made only for authorized players.
     */
    default void chera$explain(ServerPlayer player, boolean release) {
        String id = chera$heldRecipe();
        if (id.isEmpty()) return;
        if (release) {
            chera$releaseBatch();
            player.sendSystemMessage(Component.translatable("gui.chera.legacy_released"));
        } else {
            player.sendSystemMessage(Component.translatable("gui.chera.legacy_held", id));
            String hint = IndustrialRules.legacyHint(id);
            if (!hint.isEmpty()) player.sendSystemMessage(Component.translatable(hint));
            player.sendSystemMessage(Component.translatable("gui.chera.legacy_release"));
        }
    }
}
