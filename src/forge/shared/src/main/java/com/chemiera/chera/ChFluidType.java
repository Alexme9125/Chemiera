package com.chemiera.chera;

import com.chemiera.chera.data.Catalog.FluidArt;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidType;

final class ChFluidType extends FluidType {
    private final FluidArt art;

    ChFluidType(Properties p, FluidArt art) {
        super(p);
        this.art = art;
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(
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
                });
    }
}
