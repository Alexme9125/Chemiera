package com.chemiera.chera.vehicle;

import com.chemiera.chera.Chemiera;
import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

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
                DeferredRegister.create(Registries.ENTITY_TYPE, "chera");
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
                                return RigEntity.build(builder, plant.path);
                            }));
        }
        entities.register(bus);
        bus.addListener(
                RegisterPayloadHandlersEvent.class,
                event ->
                        event.registrar("1")
                                .playToServer(
                                        Control.TYPE,
                                        Control.CODEC,
                                        (msg, ctx) -> {
                                            if (ctx.player() instanceof ServerPlayer player)
                                                RigBase.receive(player, msg.vehicle(), msg.mask());
                                        }));
        if (client) FleetClient.install(bus);
    }

    record Control(int vehicle, int mask) implements CustomPacketPayload {
        static final Type<Control> TYPE = new Type<>(Chemiera.id("driving"));
        static final StreamCodec<RegistryFriendlyByteBuf, Control> CODEC =
                StreamCodec.of(
                        (buf, msg) -> {
                            buf.writeVarInt(msg.vehicle());
                            buf.writeShort(msg.mask());
                        },
                        buf -> new Control(buf.readVarInt(), buf.readUnsignedShort()));

        @Override
        public Type<Control> type() {
            return TYPE;
        }
    }
}
