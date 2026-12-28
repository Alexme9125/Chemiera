package com.chemiera.chera;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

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
                : Optional.ofNullable(ForgeRegistries.ITEMS.getValue(id(s))).orElse(Items.AIR);
    }

    /** Resolves a name to a block. */
    public static Block block(String s) {
        return Optional.ofNullable(ForgeRegistries.BLOCKS.getValue(id(s))).orElse(Blocks.AIR);
    }

    /** Resolves a name to a fluid. */
    public static Fluid fluid(String s) {
        return s == null || s.isEmpty()
                ? Fluids.EMPTY
                : Optional.ofNullable(ForgeRegistries.FLUIDS.getValue(id(s))).orElse(Fluids.EMPTY);
    }

    /** Creates a stack by registry id. */
    public static ItemStack stack(String s, int count) {
        return new ItemStack(item(s), count);
    }

    /** Qualified item key or empty string. */
    public static String itemId(ItemStack stack) {
        return stack.isEmpty()
                ? ""
                : Objects.toString(ForgeRegistries.ITEMS.getKey(stack.getItem()), "");
    }

    /** Qualified fluid key or empty string. */
    public static String fluidId(Fluid fluid) {
        return fluid == null || fluid == Fluids.EMPTY
                ? ""
                : Objects.toString(ForgeRegistries.FLUIDS.getKey(fluid), "");
    }

    static Item.Properties properties(String path) {
        return properties();
    }

    static Item.Properties properties() {
        return new Item.Properties();
    }

    static BlockBehaviour.Properties blockProps() {
        return BlockBehaviour.Properties.of();
    }

    static void tab(IEventBus bus) {
        DeferredRegister<CreativeModeTab> tabs =
                DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "chera");
        tabs.register(
                "main",
                () ->
                        CreativeModeTab.builder()
                                .title(Component.translatable("itemGroup.chera"))
                                .icon(() -> stack("catalytic_pool", 1))
                                .displayItems(
                                        (params, out) ->
                                                Chemiera.ITEMS.getEntries().stream()
                                                        .filter(
                                                                e ->
                                                                        !com.chemiera.chera.data
                                                                                .LegacyMaterials
                                                                                .hidden(
                                                                                        e.getId()
                                                                                                .getPath()))
                                                        .forEach(e -> out.accept(e.get())))
                                .build());
        tabs.register(bus);
    }
}
