package com.chemiera.chera.vehicle;

import net.minecraft.client.Minecraft;

final class RigScreenGate {
    static boolean active(Minecraft client) {
        return client.gui.screen() != null;
    }
}
