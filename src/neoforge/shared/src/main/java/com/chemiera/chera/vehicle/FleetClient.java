package com.chemiera.chera.vehicle;

import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

final class FleetClient {
    private static RigControls controls;

    static void install(IEventBus bus) {
        bus.addListener(RegisterKeyMappingsEvent.class, event -> controls = RigKeys.keys(event));
        bus.addListener(
                EntityRenderersEvent.RegisterRenderers.class,
                event -> {
                    for (Plant kind : Plant.values())
                        event.registerEntityRenderer(
                                Fleet.type(kind), ctx -> new RigRenderer(ctx, kind));
                });
        NeoForge.EVENT_BUS.addListener(
                ClientTickEvent.Post.class,
                event -> {
                    var client = Minecraft.getInstance();
                    var connection = client.getConnection();
                    if (controls == null || connection == null) return;
                    controls.update(
                            RigScreenGate.active(client),
                            (entity, keys) -> {
                                var msg = new Fleet.Control(entity, keys);
                                if (connection.hasChannel(msg)) connection.send(msg);
                            });
                });
    }
}
