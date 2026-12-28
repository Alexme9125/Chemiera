package com.chemiera.chera.gear;

import com.chemiera.chera.Chemiera;
import com.machinera.mhera.equipment.ArmorEffects;
import com.machinera.mhera.power.EuItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;

final class Suit extends ArmorItem implements ArmorEffects.Wearable {
    final boolean fused;
    private final ArmorEffects.Piece rating;

    Suit(ArmorEffects.Piece piece, Item.Properties props, boolean fusion) {
        super(
                ArmorMaterials.IRON,
                ArmorItem.Type.valueOf(
                        piece.path()
                                .substring(piece.path().lastIndexOf('_') + 1)
                                .toUpperCase(java.util.Locale.ROOT)),
                props);
        this.fused = fusion;
        this.rating = piece;
    }

    @Override
    public ArmorEffects.Piece piece() {
        return rating;
    }

    @Override
    public boolean isBarVisible(ItemStack s) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack s) {
        return (int) Math.round(13 * EuItems.stored(s) / rating.electric().capacity);
    }

    @Override
    public int getBarColor(ItemStack s) {
        return fused ? 0xf3bf41 : 0x40c8c0;
    }

    @Override
    public ResourceLocation getArmorTexture(
            ItemStack s, Entity e, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean inner) {
        return Chemiera.id(
                "textures/models/armor/"
                        + (fused ? "quantum_" : "")
                        + "engineering_layer_"
                        + (inner ? "2" : "1")
                        + ".png");
    }

    @Override
    public boolean isDamageable(ItemStack s) {
        return false;
    }
}
