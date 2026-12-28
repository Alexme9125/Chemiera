package com.chemiera.chera.vehicle;

import com.chemiera.chera.Chemiera;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** Native entity storage, interpolation and modded claim checks. */
public final class RigEntity extends RigNative {
    RigEntity(EntityType<?> type, Level level, Plant plant) {
        super(type, level, plant);
    }

    static EntityType<RigEntity> build(EntityType.Builder<RigEntity> builder, String path) {
        return builder.build(ResourceKey.create(Registries.ENTITY_TYPE, Chemiera.id(path)));
    }

    static boolean mayBreak(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state) {
        return !NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, p)).isCanceled();
    }

    static void previewMarker(ServerLevel level, ServerPlayer player, BlockPos pos) {
        level.sendParticles(
                player,
                ParticleTypes.END_ROD,
                false,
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
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 where) {
        return board(player, hand);
    }

    @Override
    public boolean canBeCollidedWith(Entity other) {
        return isAlive();
    }

    @Override
    void tell(ServerPlayer player, Component text) {
        player.sendOverlayMessage(text);
    }

    private final InterpolationHandler lerp = new InterpolationHandler(this, 2);

    @Override
    public InterpolationHandler getInterpolation() {
        return lerp;
    }

    @Override
    void clientStep() {
        lerp.interpolate();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return dismantle(source);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        out.putIntArray("chera_drive", saveMeter());
        out.store("chera_cargo", ItemStack.OPTIONAL_CODEC.listOf(), cargoList());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        in.getIntArray("chera_drive").ifPresent(this::restoreMeter);
        in.read("chera_cargo", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(this::restoreCargo);
    }
}
