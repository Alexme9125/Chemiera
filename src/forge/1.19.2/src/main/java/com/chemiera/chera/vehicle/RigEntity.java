package com.chemiera.chera.vehicle;

import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/** Forge bridge for spawn packets and terrain stepping. */
public final class RigEntity extends RigNative {
    RigEntity(EntityType<?> type, Level level, Plant plant) {
        super(type, level, plant);
        maxUpStep = plant == Plant.BORER ? .5f : 1.01f;
    }

    @Override
    boolean grounded() {
        return onGround;
    }

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
