package com.chemiera.chera.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class ViewerScreen {
    private ViewerScreen() {}

    static Screen screen() {
        return Minecraft.getInstance().gui.screen();
    }

    static void show(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }
}
