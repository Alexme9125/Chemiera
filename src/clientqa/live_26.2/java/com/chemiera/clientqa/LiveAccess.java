package com.chemiera.clientqa;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.slf4j.LoggerFactory;

final class LiveAccess {
    private LiveAccess() {}

    static Screen screen(Minecraft game) {
        return game.gui.screen();
    }

    static void show(Minecraft game, Screen screen) {
        game.gui.setScreen(screen);
    }

    static void connect(Minecraft game, int port) {
        var address = "127.0.0.1:" + port;
        var info = new ServerData("Chemiera local test", address, ServerData.Type.OTHER);
        ConnectScreen.startConnecting(
                screen(game), game, ServerAddress.parseString(address), info, false, null);
    }

    static void capture(Minecraft game, String label) {
        Screenshot.grab(
                game.gameDirectory,
                label + ".png",
                game.gameRenderer.mainRenderTarget(),
                1,
                message ->
                        LoggerFactory.getLogger("ChemieraLive")
                                .info("Screenshot {}", message.getString()));
    }
}
