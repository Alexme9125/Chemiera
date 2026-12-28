package com.chemiera.chera.sync;

import com.chemiera.chera.Chemiera;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** NeoForge server-to-client process snapshots. This channel has no serverbound messages. */
public final class ProcessSync {
    private ProcessSync() {}

    /** Registers the required play payload, login and reload transfer, and connection cleanup. */
    public static void install(IEventBus modBus, boolean client) {
        ProcessPayload.install(modBus, client);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(
                ServerStartedEvent.class, event -> ProcessServer.started(event.getServer()));
        bus.addListener(
                ServerStoppedEvent.class, event -> ProcessServer.stopped(event.getServer()));
        bus.addListener(
                EventPriority.LOWEST,
                OnDatapackSyncEvent.class,
                event -> ProcessServer.sync(event.getPlayerList(), event.getPlayer()));
        if (client) Client.install(bus);
    }

    /** Publishes the current immutable table after a Java provider update, if a server is live. */
    public static void broadcast() {
        ProcessServer.broadcast();
    }

    static Connection connection(ServerPlayer player) {
        return player.connection.getConnection();
    }

    static void send(ServerPlayer player, byte[] frame) {
        PacketDistributor.sendToPlayer(player, new Frame(frame));
    }

    record Frame(byte[] bytes) implements CustomPacketPayload {
        static final Type<Frame> TYPE = new Type<>(Chemiera.id("process_catalog"));
        static final StreamCodec<RegistryFriendlyByteBuf, Frame> CODEC =
                StreamCodec.of(
                        (buffer, packet) -> buffer.writeBytes(packet.bytes()),
                        buffer -> new Frame(ProcessServer.read(buffer)));

        @Override
        public Type<Frame> type() {
            return TYPE;
        }
    }

    private static final class Client {
        static void install(IEventBus bus) {
            bus.addListener(
                    net.neoforged.neoforge.client.event.ClientTickEvent.Post.class,
                    event -> com.chemiera.chera.compat.ViewerRefresh.tick());

            bus.addListener(
                    ClientPlayerNetworkEvent.LoggingIn.class,
                    event -> ProcessClient.login(event.getConnection()));
            bus.addListener(
                    ClientPlayerNetworkEvent.LoggingOut.class,
                    event -> ProcessClient.logout(event.getConnection()));
        }
    }
}
