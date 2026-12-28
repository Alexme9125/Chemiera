package com.chemiera.chera;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Stage files during reload, then resolve tags after binding and initial component setup. */
final class ProcessReload {
    private ProcessReload() {}

    static void install() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(
                AddServerReloadListenersEvent.class,
                event ->
                        event.addListener(
                                Chemiera.id("processes"),
                                (ResourceManagerReloadListener) ProcessData::prepare));
        bus.addListener(TagsUpdatedEvent.ServerDataLoad.class, event -> ProcessData.tagsReady());
        bus.addListener(
                ServerAboutToStartEvent.class,
                event -> ProcessData.start(event.getServer().getResourceManager()));
        bus.addListener(ServerStoppedEvent.class, event -> ProcessData.stop());
    }
}
