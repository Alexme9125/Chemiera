package com.chemiera.chera.vehicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.registries.ForgeRegistries;

abstract class RigNative extends RigBase {
    RigNative(EntityType<?> type, Level level, Plant plant) {
        super(type, level, plant);
    }

    static boolean ore(BlockState state) {
        var id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (id == null) return false;
        String path = id.getPath();
        return path.endsWith("_ore")
                || path.equals("ancient_debris")
                || (id.getNamespace().equals("chera")
                        && switch (path) {
                            case "spodumene",
                                    "sphalerite",
                                    "nickel_copper_sulfide",
                                    "bauxite",
                                    "mirabilite",
                                    "cinnabar",
                                    "limestone",
                                    "perovskite",
                                    "titanomagnetite",
                                    "pyrolusite",
                                    "realgar",
                                    "argentite" ->
                                    true;
                            default -> false;
                        });
    }

    static boolean breakAllowed(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state) {
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, p));
    }

    static boolean place(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state) {
        var before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, 2)) return false;
        if (ForgeEventFactory.onBlockPlace(p, before, Direction.UP)) {
            before.restore();
            return false;
        }
        level.updateNeighborsAt(pos, state.getBlock());
        return true;
    }

    static void mark(ServerLevel level, ServerPlayer player, BlockPos pos) {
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

    private int lerp;
    private double tx, ty, tz;
    private float tyaw;

    @Override
    public void lerpTo(
            double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        tx = x;
        ty = y;
        tz = z;
        tyaw = yaw;
        lerp = Math.max(1, Math.min(steps, 3));
    }

    @Override
    void clientStep() {
        if (lerp > 0) {
            setPos(
                    getX() + (tx - getX()) / lerp,
                    getY() + (ty - getY()) / lerp,
                    getZ() + (tz - getZ()) / lerp);
            setYRot(getYRot() + net.minecraft.util.Mth.wrapDegrees(tyaw - getYRot()) / lerp--);
        }
    }

    @Override
    public boolean canBeCollidedWith() {
        return isAlive();
    }

    @Override
    public double getPassengersRidingOffset() {
        return 1.22;
    }

    @Override
    protected void defineSynchedData() {
        data(entityData::define);
    }

    @Override
    void tell(ServerPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return dismantle(source);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return board(player, hand);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putIntArray("chera_drive", saveMeter());
        ContainerHelper.saveAllItems(tag, cargoList());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        restoreMeter(tag.getIntArray("chera_drive"));
        var items = cargoList();
        ContainerHelper.loadAllItems(tag, items);
        restoreCargo(items);
    }
}
