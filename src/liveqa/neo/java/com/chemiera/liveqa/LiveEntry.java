package com.chemiera.liveqa;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Dedicated test server entry point, compiled only for the live fixture. */
@Mod("chera_qa")
public final class LiveEntry {
    public LiveEntry() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ServerStartedEvent.class, event -> LiveServer.start(event.getServer()));
        bus.addListener(ServerTickEvent.Post.class, event -> LiveServer.tick());
        bus.addListener(ServerStoppedEvent.class, event -> LiveServer.stop());
    }
}
