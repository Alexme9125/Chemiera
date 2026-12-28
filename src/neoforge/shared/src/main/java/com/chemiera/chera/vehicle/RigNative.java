package com.chemiera.chera.vehicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

abstract class RigNative extends RigBase {
    RigNative(EntityType<?> type, Level level, Plant plant) {
        super(type, level, plant);
    }

    static boolean ore(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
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
        return RigEntity.mayBreak(level, p, pos, state);
    }

    static boolean place(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state) {
        var before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, 2)) return false;
        if (EventHooks.onBlockPlace(p, before, Direction.UP)) {
            before.restore();
            return false;
        }
        level.updateNeighborsAt(pos, state.getBlock());
        return true;
    }

    static void mark(ServerLevel level, ServerPlayer player, BlockPos pos) {
        RigEntity.previewMarker(level, player, pos);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        data(builder::define);
    }

    @Override
    boolean grounded() {
        return onGround();
    }

    @Override
    public float maxUpStep() {
        return kind == Plant.BORER ? .5f : 1.01f;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(
            Entity passenger, EntityDimensions size, float fraction) {
        return new Vec3(0, 1.22, 0);
    }
}
