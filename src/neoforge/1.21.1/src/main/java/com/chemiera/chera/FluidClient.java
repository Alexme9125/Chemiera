package com.chemiera.chera;

import com.chemiera.chera.data.Catalog;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.*;

final class FluidClient {
    static void install(IEventBus bus) {
        bus.addListener(
                RegisterClientExtensionsEvent.class,
                event -> {
                    for (var m : Chemiera.MEDIA) {
                        var art = Catalog.fluidArt(m.name);
                        event.registerFluidType(
                                new IClientFluidTypeExtensions() {
                                    public ResourceLocation getStillTexture() {
                                        return Chemiera.id(art.still());
                                    }

                                    public ResourceLocation getFlowingTexture() {
                                        return Chemiera.id(art.flowing());
                                    }

                                    public int getTintColor() {
                                        return art.tint();
                                    }
                                },
                                m.type.get());
                    }
                });
    }
}
