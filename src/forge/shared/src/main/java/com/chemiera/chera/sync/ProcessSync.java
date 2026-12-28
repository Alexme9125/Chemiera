package com.chemiera.chera.sync;

import com.chemiera.chera.Chemiera;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** Forge server-to-client process snapshots. This channel has no serverbound messages. */
public final class ProcessSync {
    private static SimpleChannel link;

    private ProcessSync() {}

    /** Registers the required play channel, login and reload transfer, and connection cleanup. */
    public static void install(boolean client) {
        link =
                NetworkRegistry.newSimpleChannel(
                        Chemiera.id("process_catalog"),
                        () -> ProcessWire.VERSION,
                        ProcessWire.VERSION::equals,
                        ProcessWire.VERSION::equals);
        link.messageBuilder(Frame.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((msg, buffer) -> buffer.writeBytes(msg.bytes()))
                .decoder(buffer -> new Frame(ProcessServer.read(buffer)))
                .consumerMainThread(
                        (msg, context) -> {
                            if (client)
                                ProcessClient.receive(
                                        context.get().getNetworkManager(), msg.bytes());
                        })
                .add();
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((ServerStartedEvent event) -> ProcessServer.started(event.getServer()));
        bus.addListener((ServerStoppedEvent event) -> ProcessServer.stopped(event.getServer()));
        bus.addListener(
                EventPriority.LOWEST,
                (OnDatapackSyncEvent event) ->
                        ProcessServer.sync(event.getPlayerList(), event.getPlayer()));
        if (client) Client.install(bus);
    }

    /** Publishes the current immutable table after a Java provider update, if a server is live. */
    public static void broadcast() {
        ProcessServer.broadcast();
    }

    static Connection connection(ServerPlayer player) {
        return player.connection.connection;
    }

    static void send(ServerPlayer player, byte[] frame) {
        link.sendTo(new Frame(frame), connection(player), NetworkDirection.PLAY_TO_CLIENT);
    }

    private record Frame(byte[] bytes) {}

    private static final class Client {
        static void install(IEventBus bus) {
            bus.addListener(
                    (net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
                        if (event.phase == net.minecraftforge.event.TickEvent.Phase.END)
                            com.chemiera.chera.compat.ViewerRefresh.tick();
                    });

            bus.addListener(
                    (ClientPlayerNetworkEvent.LoggingIn event) ->
                            ProcessClient.login(event.getConnection()));
            bus.addListener(
                    (ClientPlayerNetworkEvent.LoggingOut event) ->
                            ProcessClient.logout(event.getConnection()));
        }
    }
}
