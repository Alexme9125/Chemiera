package com.chemiera.chera.legacy;

import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Earlier NeoForge 26.x Machinera builds traverse a deferred named set during recipe preparation.
 * The first tag bind has not happened at this point. Supply our two known ingots for that specific
 * lookup only. Bound tags and namespace strings retain the host's original mapping functions.
 * Anchor to the named recipe event handler, independent of compiler-assigned lambda names.
 */
@Mixin(targets = "com.machinera.mhera.industrial.ChemicalPoolNative", remap = false)
abstract class LegacyOreTags {
    @ModifyArg(
            method = "bindOreCooking(Lnet/neoforged/neoforge/event/ModifyRecipeJsonsEvent;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Ljava/util/stream/Stream;flatMap(Ljava/util/function/Function;)Ljava/util/stream/Stream;"),
            index = 0)
    private static Function<Object, Stream<?>> chera$deferredIngots(
            Function<Object, Stream<?>> original) {
        return value -> {
            if (!(value instanceof HolderSet.Named<?> tag) || tag.isBound())
                return original.apply(value);
            var key = tag.key().location();
            if (!key.getNamespace().equals("c")) return Stream.empty();
            String path =
                    switch (key.getPath()) {
                        case "ingots/nickel" -> "nickel_ingot";
                        case "ingots/zinc" -> "zinc_ingot";
                        default -> "";
                    };
            if (path.isEmpty()) return Stream.empty();
            return BuiltInRegistries.ITEM
                    .getOptional(Identifier.fromNamespaceAndPath("chera", path))
                    .stream()
                    .map(net.minecraft.world.item.Item::builtInRegistryHolder);
        };
    }
}
