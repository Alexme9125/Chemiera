package com.chemiera.chera.machine;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.api.MachineRule;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** Gameplay-facing profile names and the server-owned conversion of an empty pool frame. */
public final class MachineRules {
    private MachineRules() {}

    static final String FRAME = "catalytic_pool";
    static final String PROGRAMMER = "mhera:advanced_circuit";

    /** Rejects invalid icons before the loader publishes a candidate. */
    public static void validate(Gameplay.State state) {
        for (var rule : state.machines().values()) {
            var item = Chemiera.item(rule.icon());
            if (item == null || item == Items.AIR)
                throw new IllegalArgumentException(
                        "Unavailable icon " + rule.icon() + " for " + rule.id());
        }
    }

    /** Stable registry identity for a recipe viewer or handbook icon. */
    public static String icon(String machine) {
        if (!machine.contains(":")) return "chera:" + machine;
        var rule = Gameplay.current().machines().get(machine);
        return rule == null ? MachineRule.FRAME : rule.icon();
    }

    /** The optional resource-pack translation takes priority over the pack author's fallback. */
    public static Component title(String machine) {
        if (!machine.contains(":")) return Component.translatable("block.chera." + machine);
        var rule = Gameplay.current().machines().get(machine);
        if (rule == null) return Component.literal(machine);
        return Language.getInstance().has(rule.translation())
                ? Component.translatable(rule.translation())
                : Component.literal(rule.name());
    }

    static boolean supported(String machine) {
        return machine.contains(":")
                || FRAME.equals(machine) && !Gameplay.current().machines().isEmpty();
    }

    static boolean program(ProcessNode node, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND
                || !supported(node.machine())
                || !player.getItemInHand(hand).is(Chemiera.item(PROGRAMMER))) return false;
        if (!(player instanceof ServerPlayer server) || !(node.getLevel() instanceof ServerLevel))
            return true;
        String current = node.machine();
        String next = FRAME;
        for (String id : Gameplay.current().machines().keySet()) {
            if (FRAME.equals(current) || id.compareTo(current) > 0) {
                next = id;
                break;
            }
        }
        if (!Gameplay.current().machines().containsKey(current) && !FRAME.equals(current))
            next = FRAME;
        boolean ok = node.configureMachine(server, next);
        com.chemiera.chera.gear.Gear.say(
                server,
                ok
                        ? Component.translatable("gui.chera.profile_changed", title(next), next)
                        : Component.translatable("gui.chera.profile_busy"),
                true);
        return true;
    }
}
