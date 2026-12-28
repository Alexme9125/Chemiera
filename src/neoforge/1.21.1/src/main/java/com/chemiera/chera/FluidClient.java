package com.chemiera.chera;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.*;

final class FluidClient {
    static void install(IEventBus bus) {
        bus.addListener(
                RegisterClientExtensionsEvent.class,
                event -> {
                    for (var m : Chemiera.MEDIA) {
                        event.registerFluidType(
                                new IClientFluidTypeExtensions() {
                                    public ResourceLocation getStillTexture() {
                                        return Chemiera.id("block/fluid_still");
                                    }

                                    public ResourceLocation getFlowingTexture() {
                                        return Chemiera.id("block/fluid_flow");
                                    }

                                    public int getTintColor() {
                                        return Content.color(m.name);
                                    }
                                },
                                m.type.get());
                    }
                });
    }
}
