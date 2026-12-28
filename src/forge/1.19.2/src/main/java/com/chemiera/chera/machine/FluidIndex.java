package com.chemiera.chera.machine;

import net.minecraft.world.level.material.Fluid;

final class FluidIndex {
    private FluidIndex() {}

    static int number(Fluid fluid) {
        return net.minecraft.core.Registry.FLUID.getId(fluid);
    }

    static Fluid fluid(int number) {
        return net.minecraft.core.Registry.FLUID.byId(number);
    }
}
