package com.chemiera.liveqa;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;

/** Dedicated test server entry point, compiled only for the live fixture. */
@Mod("chera_qa")
public final class LiveEntry {
    public LiveEntry() {
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener((ServerStartedEvent event) -> LiveServer.start(event.getServer()));
        bus.addListener(
                (TickEvent.ServerTickEvent event) -> {
                    if (event.phase == TickEvent.Phase.END) LiveServer.tick();
                });
        bus.addListener((ServerStoppedEvent event) -> LiveServer.stop());
    }
}
