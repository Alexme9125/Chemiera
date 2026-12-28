package com.chemiera.chera.gear;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.ItemStack;

/** Version-specific stack storage. Only named keys and the original name/enchantments migrate. */
public abstract class GearData {
    private static CompoundTag tag(ItemStack s) {
        return s.getOrCreateTag();
    }

    public static String text(ItemStack s, String key) {
        return tag(s).getString("chera_" + key);
    }

    public static int number(ItemStack s, String key) {
        return tag(s).getInt("chera_" + key);
    }

    public static void putNumber(ItemStack s, String key, int value) {
        tag(s).putInt("chera_" + key, value);
    }

    public static void putText(ItemStack s, String key, String value) {
        tag(s).putString("chera_" + key, value);
    }

    public static void say(
            ServerPlayer p, net.minecraft.network.chat.Component text, boolean overlay) {
        if (overlay) p.displayClientMessage(text, true);
        else p.sendSystemMessage(text);
    }

    static void transferMetadata(ItemStack from, ItemStack dest) {
        if (from.hasCustomHoverName()) dest.setHoverName(from.getHoverName());
        if (from.isEnchanted())
            dest.getOrCreateTag().put("Enchantments", from.getEnchantmentTags().copy());
    }

    static ServerLevel server(ServerPlayer p) {
        return (ServerLevel) p.level();
    }

    static void mobility(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 24, 0, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP, 24, 0, false, false, false));
    }
}
