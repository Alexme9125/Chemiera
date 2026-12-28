package com.chemiera.clientqa;

import net.minecraft.client.Minecraft;

final class ScreenAccess {
    private ScreenAccess() {}

    static boolean ready(Minecraft game) {
        return game.screen != null && game.getOverlay() == null;
    }

    static void continueWarning(Minecraft game) {
        var screen = game.screen;
        if (!name(game).equals("LoadingErrorScreen")) return;
        NoticeAccess.proceed(screen);
    }

    static String name(Minecraft game) {
        return game.screen.getClass().getSimpleName();
    }
}
