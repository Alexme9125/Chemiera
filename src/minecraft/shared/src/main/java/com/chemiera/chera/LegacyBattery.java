package com.chemiera.chera;

import com.chemiera.chera.gear.Gear;
import com.machinera.mhera.power.EuItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Historical batteries retain their own data, even when a host upgrade adds the native product. */
final class LegacyBattery extends Item implements EuItem {
    private final int capacity;
    private final int tier;
    private final int rate;

    LegacyBattery(String path, Properties properties) {
        super(properties.stacksTo(1));
        capacity =
                switch (path) {
                    case "legacy_lead_acid_battery" -> 8_000_000;
                    case "legacy_lithium_iron_phosphate_battery" -> 80_000_000;
                    case "legacy_ternary_lithium_battery" -> 160_000_000;
                    default -> throw new IllegalArgumentException(path);
                };
        tier = capacity == 8_000_000 ? 3 : 4;
        rate = capacity == 8_000_000 ? 8192 : capacity == 80_000_000 ? 32368 : 131072;
    }

    @Override
    public double getStoredEu(ItemStack stack) {
        return Math.max(0, Math.min(capacity, Gear.number(stack, "legacy_fe")));
    }

    @Override
    public void setStoredEu(ItemStack stack, double fe) {
        Gear.putNumber(stack, "legacy_fe", (int) Math.max(0, Math.min(capacity, fe)));
    }

    @Override
    public double getMaxEu(ItemStack stack) {
        return capacity;
    }

    @Override
    public int getEuTier(ItemStack stack) {
        return tier;
    }

    @Override
    public boolean canProvideEu(ItemStack stack) {
        return true;
    }

    @Override
    public double getTransferLimit(ItemStack stack) {
        return rate;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return (int) Math.ceil(13 * getStoredEu(stack) / capacity);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x39bfb6;
    }
}
