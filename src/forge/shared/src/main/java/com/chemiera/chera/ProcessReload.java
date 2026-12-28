package com.chemiera.chera;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

/** Stage files during reload, then resolve tags after binding and initial component setup. */
final class ProcessReload {
    private ProcessReload() {}

    static void install() {
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(
                (AddReloadListenerEvent event) ->
                        event.addListener((ResourceManagerReloadListener) ProcessData::prepare));
        bus.addListener(
                (TagsUpdatedEvent event) -> {
                    if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD)
                        ProcessData.tagsReady();
                });
        bus.addListener(
                (ServerAboutToStartEvent event) ->
                        ProcessData.start(event.getServer().getResourceManager()));
        bus.addListener((ServerStoppedEvent event) -> ProcessData.stop());
    }
}
