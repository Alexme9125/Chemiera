package com.chemiera.chera.vehicle;

import com.chemiera.chera.Chemiera;
import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Loader bindings for operator input and the four construction entities. */
public final class Fleet {
    private static final EnumMap<Plant, Supplier<EntityType<RigEntity>>> TYPES =
            new EnumMap<>(Plant.class);

    private Fleet() {}

    /** Creates the item for one catalog vehicle entry. */
    public static Item item(String path, Item.Properties properties) {
        return new RigItem(path, properties);
    }

    static EntityType<RigEntity> type(Plant plant) {
        return TYPES.get(plant).get();
    }

    /** Places into an empty loaded cell with world, player and cancellable loader checks. */
    public static boolean place(
            net.minecraft.server.level.ServerLevel level,
            net.minecraft.server.level.ServerPlayer player,
            net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state) {
        if (!player.mayBuild()
                || player.isSpectator()
                || !level.isInWorldBounds(pos)
                || !level.getWorldBorder().isWithinBounds(pos)
                || !level.hasChunkAt(pos)
                || !level.mayInteract(player, pos)
                || !level.getBlockState(pos).isAir()
                || !state.canSurvive(level, pos)
                || !level.isUnobstructed(
                        state, pos, net.minecraft.world.phys.shapes.CollisionContext.empty()))
            return false;
        return RigNative.place(level, player, pos, state);
    }

    /** Registers entities and the driver-only command channel. */
    public static void install(IEventBus bus, boolean client) {
        DeferredRegister<EntityType<?>> entities =
                DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "chera");
        for (Plant plant : Plant.values()) {
            TYPES.put(
                    plant,
                    entities.register(
                            plant.path,
                            () -> {
                                var builder =
                                        EntityType.Builder.<RigEntity>of(
                                                        (type, level) ->
                                                                new RigEntity(type, level, plant),
                                                        MobCategory.MISC)
                                                .sized(plant.width, plant.height)
                                                .clientTrackingRange(10)
                                                .updateInterval(1);
                                return builder.build("chera:" + plant.path);
                            }));
        }
        entities.register(bus);
        var link =
                NetworkRegistry.newSimpleChannel(
                        Chemiera.id("driving"), () -> "1", "1"::equals, "1"::equals);
        link.messageBuilder(Control.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(
                        (msg, buf) -> {
                            buf.writeVarInt(msg.vehicle());
                            buf.writeShort(msg.mask());
                        })
                .decoder(buf -> new Control(buf.readVarInt(), buf.readUnsignedShort()))
                .consumerMainThread(
                        (msg, ctx) -> {
                            var player = ctx.get().getSender();
                            if (player != null) RigBase.receive(player, msg.vehicle(), msg.mask());
                        })
                .add();
        if (client) FleetClient.install(bus, link);
    }

    record Control(int vehicle, int mask) {}
}
