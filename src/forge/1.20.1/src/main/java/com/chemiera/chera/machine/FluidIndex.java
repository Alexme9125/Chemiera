package com.chemiera.chera.machine;

import net.minecraft.world.level.material.Fluid;

final class FluidIndex {
    private FluidIndex() {}

    static int number(Fluid fluid) {
        return net.minecraft.core.registries.BuiltInRegistries.FLUID.getId(fluid);
    }

    static Fluid fluid(int number) {
        return net.minecraft.core.registries.BuiltInRegistries.FLUID.byId(number);
    }
}
