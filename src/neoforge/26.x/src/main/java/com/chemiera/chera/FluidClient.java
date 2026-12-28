package com.chemiera.chera;

import com.chemiera.chera.data.Catalog;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSource;

final class FluidClient {
    static void install(IEventBus bus) {
        bus.addListener(
                RegisterFluidModelsEvent.class,
                event -> {
                    for (var m : Chemiera.MEDIA) {
                        var art = Catalog.fluidArt(m.name);
                        var model =
                                new FluidModel.Unbaked(
                                        new Material(Chemiera.id(art.still())),
                                        new Material(Chemiera.id(art.flowing())),
                                        null,
                                        (FluidTintSource) state -> art.tint());
                        event.register(model, m.still.get(), m.flow.get());
                    }
                });
    }
}
