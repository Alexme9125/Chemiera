package com.chemiera.clientqa;

import net.minecraft.client.Minecraft;

final class ClientTour {
    private ClientTour() {}

    static boolean advance(Minecraft game) {
        return false;
    }

    static void finish(Minecraft game) {
        game.stop();
    }
}
