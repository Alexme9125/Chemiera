package com.chemiera.chera.vehicle;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.simple.SimpleChannel;

final class FleetClient {
    private static RigControls controls;

    static void install(IEventBus bus, SimpleChannel channel) {
        bus.addListener(
                (RegisterKeyMappingsEvent event) ->
                        controls =
                                new RigControls(
                                        (key, code) ->
                                                new KeyMapping(
                                                        key, code, "key.categories.chera.driving"),
                                        event::register));
        bus.addListener(
                (EntityRenderersEvent.RegisterRenderers event) -> {
                    for (Plant kind : Plant.values())
                        event.registerEntityRenderer(
                                Fleet.type(kind), ctx -> new RigRenderer(ctx, kind));
                });
        MinecraftForge.EVENT_BUS.addListener(
                (TickEvent.ClientTickEvent event) -> {
                    if (event.phase != TickEvent.Phase.END || controls == null) return;
                    controls.update(
                            Minecraft.getInstance().screen != null,
                            (entity, keys) ->
                                    channel.sendToServer(new Fleet.Control(entity, keys)));
                });
    }
}
