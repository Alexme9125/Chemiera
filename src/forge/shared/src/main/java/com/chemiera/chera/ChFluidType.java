package com.chemiera.chera;

import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

final class ChFluidType extends FluidType {
    private final int tint;

    ChFluidType(Properties p, int tint) {
        super(p);
        this.tint = tint;
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(
                new IClientFluidTypeExtensions() {
                    public ResourceLocation getStillTexture() {
                        return Chemiera.id("block/fluid_still");
                    }

                    public ResourceLocation getFlowingTexture() {
                        return Chemiera.id("block/fluid_flow");
                    }

                    public int getTintColor() {
                        return tint;
                    }
                });
    }
}
