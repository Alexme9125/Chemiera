package com.chemiera.chera.vehicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Native entity storage, interpolation and modded claim checks. */
public final class RigEntity extends RigNative {
    RigEntity(EntityType<?> type, Level level, Plant plant) {
        super(type, level, plant);
    }

    static EntityType<RigEntity> build(EntityType.Builder<RigEntity> builder, String path) {
        return builder.build("chera:" + path);
    }

    static boolean mayBreak(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state) {
        return !NeoForge.EVENT_BUS
                .post(new BlockEvent.BreakEvent(level, pos, state, p))
                .isCanceled();
    }

    static void previewMarker(ServerLevel level, ServerPlayer player, BlockPos pos) {
        level.sendParticles(
                player,
                ParticleTypes.END_ROD,
                false,
                pos.getX() + .5,
                pos.getY() + .7,
                pos.getZ() + .5,
                1,
                0,
                0,
                0,
                0);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return board(player, hand);
    }

    @Override
    public boolean canBeCollidedWith() {
        return isAlive();
    }

    @Override
    void tell(ServerPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }

    private double tx, ty, tz;
    private int lerp;
    private float yaw;

    @Override
    public void lerpTo(double x, double y, double z, float heading, float pitch, int steps) {
        tx = x;
        ty = y;
        tz = z;
        yaw = heading;
        lerp = Math.max(1, Math.min(steps, 3));
    }

    @Override
    void clientStep() {
        if (lerp > 0) lerpPositionAndRotationStep(lerp--, tx, ty, tz, yaw, 0);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return dismantle(source);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putIntArray("chera_drive", saveMeter());
        ContainerHelper.saveAllItems(tag, cargoList(), registryAccess());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        restoreMeter(tag.getIntArray("chera_drive"));
        var items = cargoList();
        ContainerHelper.loadAllItems(tag, items, registryAccess());
        restoreCargo(items);
    }
}
