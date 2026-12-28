package com.chemiera.chera;

import com.chemiera.chera.data.LegacyMaterials;
import com.chemiera.chera.gear.Gear;
import com.machinera.mhera.logistics.CellPlatform;
import com.machinera.mhera.power.EuItems;
import com.machinera.mhera.power.FeItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;

/**
 * Optional one-way stock conversion. No world-wide inventory walk is needed. Old containers can
 * remain in storage; a driver holding a legacy battery can still discharge it directly.
 */
public final class LegacyStock {
    private LegacyStock() {}

    /**
     * Returns the original object if no lossless conversion is available. Never mutates the input.
     */
    public static ItemStack convert(ItemStack stack) {
        if (stack.isEmpty()) return stack;
        ItemStack next;
        if (CellPlatform.isCell(stack)) {
            var fluid = CellPlatform.contents(stack);
            String actual = fluid.id();
            if (!actual.startsWith("chera:legacy_") || fluid.amount() <= 0) return stack;
            String target = LegacyMaterials.canonical(actual);
            if (!target.startsWith("mhera:")
                    || Chemiera.fluid(target) == Fluids.EMPTY
                    || !CellPlatform.admits(stack, target)) return stack;
            next = CellPlatform.withContents(stack, target, fluid.amount());
            var result = CellPlatform.contents(next);
            if (!target.equals(result.id()) || fluid.amount() != result.amount()) return stack;
        } else {
            String actual = Chemiera.itemId(stack);
            if (!actual.startsWith("chera:legacy_")) return stack;
            boolean bucket = actual.endsWith("_bucket");
            String material = bucket ? actual.substring(0, actual.length() - 7) : actual;
            String target = LegacyMaterials.canonical(material);
            if (!target.startsWith("mhera:")) return stack;
            if (bucket) target += "_bucket";
            next = CellPlatform.retype(stack.copy(), target);
            if (!Chemiera.itemId(next).equals(target)) return stack;
            if (stack.getItem() instanceof LegacyBattery) {
                if (stack.getCount() != 1) return stack;
                long stored = FeItems.stored(stack);
                if (stored > FeItems.capacity(next)) return stack;
                Gear.putNumber(next, "legacy_fe", 0);
                EuItems.restoreEnergy(next, stored);
                if (FeItems.stored(next) != stored) return stack;
            }
        }
        if (next.isEmpty() || next.getMaxStackSize() < stack.getCount()) return stack;
        next.setCount(stack.getCount());
        return next;
    }

    static void describe(ItemStack stack, java.util.List<Component> lines) {
        if (stack.isEmpty()) return;
        String key = Chemiera.itemId(stack);
        if (CellPlatform.isCell(stack)) key = CellPlatform.contents(stack).id();
        if (!key.startsWith("chera:legacy_") || !LegacyMaterials.hidden(key.substring(6))) return;
        lines.add(
                Component.translatable("info.chera.legacy_help")
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
        lines.add(
                Component.translatable("info.chera.legacy_balance")
                        .withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
    }

    static boolean use(Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown() || player.isSpectator()) return false;
        var held = player.getItemInHand(hand);
        var converted = convert(held);
        if (held == converted) return false;
        if (player instanceof ServerPlayer server) {
            if (player.getItemInHand(hand) != held) return false;
            player.setItemInHand(hand, converted);
            Gear.say(
                    server,
                    Component.translatable(
                            "info.chera.legacy_converted",
                            converted.getCount(),
                            converted.getHoverName()),
                    true);
        }
        return true;
    }
}
