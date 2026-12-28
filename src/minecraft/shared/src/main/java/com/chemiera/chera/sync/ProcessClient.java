package com.chemiera.chera.sync;

import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/** Loaded only by the physical client. Forge and NeoForge dispatch on the client thread. */
final class ProcessClient {
    private static final ProcessSession SESSION = new ProcessSession();

    private ProcessClient() {}

    static void login(Connection connection) {
        SESSION.login(
                connection,
                connection == null
                        || connection.isMemoryConnection()
                        || Minecraft.getInstance().getSingleplayerServer() != null);
    }

    static void logout(Connection connection) {
        SESSION.logout(connection);
    }

    static void receive(Connection connection, byte[] frame) {
        var game = Minecraft.getInstance();
        var play = game.getConnection();
        if (play == null
                || play.getConnection() != connection
                || !connection.isConnected()
                || connection.isMemoryConnection()
                || game.getSingleplayerServer() != null) return;
        try {
            SESSION.accept(connection, frame);
        } catch (IllegalArgumentException invalid) {
            LoggerFactory.getLogger("Chemiera").warn("Rejected invalid process catalog", invalid);
            connection.disconnect(Component.literal("Invalid Chemiera process catalog"));
        }
    }
}
