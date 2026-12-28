package com.chemiera.chera.gear;

import com.chemiera.chera.Chemiera;
import com.machinera.mhera.equipment.ArmorEffects;
import com.machinera.mhera.power.EuItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

final class Suit extends Item implements ArmorEffects.Wearable {
    final boolean fused;
    private final ArmorEffects.Piece rating;

    Suit(ArmorEffects.Piece piece, Item.Properties props, boolean fusion) {
        super(
                props.component(
                        DataComponents.EQUIPPABLE,
                        Equippable.builder(piece.slot())
                                .setAsset(
                                        ResourceKey.create(
                                                EquipmentAssets.ROOT_ID,
                                                Chemiera.id(
                                                        fusion
                                                                ? "quantum_engineering"
                                                                : "engineering")))
                                .build()));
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
}
