package com.chemiera.clientqa;

import net.minecraft.client.Minecraft;

final class ScreenAccess {
    private ScreenAccess() {}

    static boolean ready(Minecraft game) {
        return game.gui.screen() != null && game.gui.overlay() == null;
    }

    static void continueWarning(Minecraft game) {
        var screen = game.gui.screen();
        if (!name(game).equals("LoadingErrorScreen")) return;
        NoticeAccess.proceed(screen);
    }

    static String name(Minecraft game) {
        return game.gui.screen().getClass().getSimpleName();
    }
}
