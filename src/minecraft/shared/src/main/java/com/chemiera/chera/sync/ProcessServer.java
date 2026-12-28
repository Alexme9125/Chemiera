package com.chemiera.chera.sync;

import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;

/** One transmission per login or reload, with a single encoding shared by the remote recipients. */
final class ProcessServer {
    private static final ProcessPublisher<MinecraftServer, ServerPlayer> PUBLISHER =
            new ProcessPublisher<>(ProcessServer::remote, ProcessSync::send);

    private ProcessServer() {}

    static void started(MinecraftServer server) {
        PUBLISHER.started(server);
    }

    static void stopped(MinecraftServer server) {
        PUBLISHER.stopped(server);
    }

    static void broadcast() {
        broadcast(PUBLISHER.current());
    }

    private static void broadcast(MinecraftServer server) {
        if (server == null || server != PUBLISHER.current()) return;
        if (!server.isSameThread()) {
            server.execute(() -> broadcast(server));
            return;
        }
        sync(server.getPlayerList(), null);
    }

    static void sync(PlayerList players, ServerPlayer joining) {
        PUBLISHER.send(
                players.getServer(), joining == null ? players.getPlayers() : List.of(joining));
    }

    private static boolean remote(ServerPlayer player) {
        if (player.connection == null) return false;
        var connection = ProcessSync.connection(player);
        return connection != null && !connection.isMemoryConnection() && connection.isConnected();
    }

    static byte[] read(FriendlyByteBuf buffer) {
        int size = buffer.readableBytes();
        if (size <= 0 || size > ProcessWire.MAX_FRAME)
            throw new IllegalArgumentException("Invalid Chemiera process frame size " + size);
        byte[] frame = new byte[size];
        buffer.readBytes(frame);
        return frame;
    }
}
