package com.chemiera.chera.vehicle;

import com.chemiera.chera.api.Gameplay;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** A deployable item. All collision and ownership checks are authoritative on the server. */
final class RigItem extends Item {
    private final Plant kind;

    RigItem(String path, Properties properties) {
        super(properties.stacksTo(1));
        this.kind = Plant.identify(path);
    }

    @Override
    public InteractionResult useOn(UseOnContext use) {
        var p = use.getPlayer();
        Level level = use.getLevel();
        if (p == null || !p.mayBuild() || p.isSpectator()) return InteractionResult.FAIL;
        var at = use.getClickedPos().relative(use.getClickedFace());
        if (!level.hasChunkAt(at) || !level.mayInteract(p, at)) return InteractionResult.FAIL;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!Gameplay.current().vehicles().containsKey(kind.id())) return InteractionResult.FAIL;
        EntityType<RigEntity> type = Fleet.type(kind);
        var rig = new RigEntity(type, level, kind);
        rig.setPos(at.getX() + .5, at.getY(), at.getZ() + .5);
        rig.setYRot(Driver.cardinal(p.getYRot()));
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) {
                BlockPos floor = at.offset(x, 0, z);
                if (!level.hasChunkAt(floor)
                        || !level.isInWorldBounds(floor)
                        || !level.isInWorldBounds(floor.above((int) kind.height))
                        || !level.mayInteract(p, floor)) return InteractionResult.FAIL;
            }
        var bounds = rig.getBoundingBox();
        if (!level.getWorldBorder().isWithinBounds(bounds)
                || !level.noCollision(rig, bounds)
                || !level.getEntities(
                                rig,
                                bounds,
                                other ->
                                        other instanceof RigBase
                                                || other
                                                        instanceof
                                                        net.minecraft.world.entity.LivingEntity)
                        .isEmpty()) {
            if (p instanceof ServerPlayer pilot)
                rig.tell(pilot, Component.translatable("vehicle.chera.space"));
            return InteractionResult.FAIL;
        }
        if (!level.addFreshEntity(rig)) return InteractionResult.FAIL;
        if (!p.isCreative()) use.getItemInHand().shrink(1);
        if (p instanceof ServerPlayer pilot)
            rig.tell(pilot, Component.translatable("vehicle.chera.deployed"));
        return InteractionResult.SUCCESS;
    }
}
