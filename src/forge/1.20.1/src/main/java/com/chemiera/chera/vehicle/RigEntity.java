package com.chemiera.chera.vehicle;

import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkHooks;

/** Forge bridge for spawn packets and terrain stepping. */
public final class RigEntity extends RigNative {
    RigEntity(EntityType<?> type, Level level, Plant plant) {
        super(type, level, plant);
        setMaxUpStep(plant == Plant.BORER ? .5f : 1.01f);
    }

    @Override
    boolean grounded() {
        return onGround();
    }

    @Override
    public Packet<net.minecraft.network.protocol.game.ClientGamePacketListener>
            getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
