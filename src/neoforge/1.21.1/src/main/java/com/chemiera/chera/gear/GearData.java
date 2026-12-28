package com.chemiera.chera.gear;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Version-specific stack storage. Only named keys and the original name/enchantments migrate. */
public abstract class GearData {
    private static CompoundTag tag(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static String text(ItemStack s, String key) {
        return tag(s).getString("chera_" + key);
    }

    public static int number(ItemStack s, String key) {
        return tag(s).getInt("chera_" + key);
    }

    public static void putNumber(ItemStack s, String key, int value) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putInt("chera_" + key, value));
    }

    public static void putText(ItemStack s, String key, String value) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putString("chera_" + key, value));
    }

    public static void say(
            ServerPlayer p, net.minecraft.network.chat.Component text, boolean overlay) {
        if (overlay) p.displayClientMessage(text, true);
        else p.sendSystemMessage(text);
    }

    static void transferMetadata(ItemStack from, ItemStack dest) {
        if (from.has(DataComponents.CUSTOM_NAME))
            dest.set(DataComponents.CUSTOM_NAME, from.get(DataComponents.CUSTOM_NAME));
        if (from.has(DataComponents.ENCHANTMENTS))
            dest.set(DataComponents.ENCHANTMENTS, from.get(DataComponents.ENCHANTMENTS));
    }

    static ServerLevel server(ServerPlayer p) {
        return (ServerLevel) p.level();
    }

    static void mobility(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 24, 0, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP, 24, 0, false, false, false));
    }
}
