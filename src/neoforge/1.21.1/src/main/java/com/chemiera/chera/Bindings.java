package com.chemiera.chera;

import java.util.Objects;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.*;

/** Registry lookups for the local Minecraft version. */
public abstract class Bindings {
    /** Resolves a full key or a local path. */
    public static ResourceLocation id(String s) {
        return ResourceLocation.tryParse(s.contains(":") ? s : "chera:" + s);
    }

    /** Returns the registered item or air. */
    public static Item item(String s) {
        return s == null || s.isEmpty()
                ? Items.AIR
                : BuiltInRegistries.ITEM.getOptional(id(s)).orElse(Items.AIR);
    }

    /** Resolves a name to a block. */
    public static Block block(String s) {
        return BuiltInRegistries.BLOCK.getOptional(id(s)).orElse(Blocks.AIR);
    }

    /** Resolves a name to a fluid. */
    public static Fluid fluid(String s) {
        return s == null || s.isEmpty()
                ? Fluids.EMPTY
                : BuiltInRegistries.FLUID.getOptional(id(s)).orElse(Fluids.EMPTY);
    }

    /** Creates a stack by registry id. */
    public static ItemStack stack(String s, int count) {
        return new ItemStack(item(s), count);
    }

    /** Qualified item key or empty string. */
    public static String itemId(ItemStack stack) {
        return stack.isEmpty()
                ? ""
                : Objects.toString(BuiltInRegistries.ITEM.getKey(stack.getItem()), "");
    }

    /** Qualified fluid key or empty string. */
    public static String fluidId(Fluid fluid) {
        return fluid == null || fluid == Fluids.EMPTY
                ? ""
                : Objects.toString(BuiltInRegistries.FLUID.getKey(fluid), "");
    }
}
