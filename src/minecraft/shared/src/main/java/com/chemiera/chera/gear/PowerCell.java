package com.chemiera.chera.gear;

import com.machinera.mhera.power.EuItem;
import net.minecraft.world.item.*;

/** Removable FE supply for electric construction equipment. */
final class PowerCell extends Item implements EuItem {
    PowerCell(Properties p) {
        super(p.stacksTo(1));
    }

    public double getStoredEu(ItemStack s) {
        return Gear.number(s, "traction");
    }

    public void setStoredEu(ItemStack s, double n) {
        Gear.putNumber(s, "traction", (int) Math.max(0, Math.min(getMaxEu(s), n)));
    }

    public double getMaxEu(ItemStack s) {
        return 16000000;
    }

    public int getEuTier(ItemStack s) {
        return 3;
    }

    public boolean canProvideEu(ItemStack s) {
        return true;
    }

    public double getTransferLimit(ItemStack s) {
        return 32000;
    }

    public int getBarWidth(ItemStack s) {
        return (int) Math.ceil(13 * getStoredEu(s) / getMaxEu(s));
    }

    public boolean isBarVisible(ItemStack s) {
        return true;
    }

    public int getBarColor(ItemStack s) {
        return 0x45ced1;
    }
}
