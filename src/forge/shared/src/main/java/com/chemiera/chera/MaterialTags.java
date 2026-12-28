package com.chemiera.chera;

import java.util.List;
import java.util.TreeSet;
import java.util.function.BiPredicate;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;

/** Reads the currently bound server tags. Call after the server's tag update event. */
public final class MaterialTags {
    private MaterialTags() {}

    /** Sorted item IDs for a namespaced tag without '#'. Unknown tags return an empty list. */
    public static List<String> items(String tag) {
        return members(
                ForgeRegistries.ITEMS,
                tag,
                Items.AIR,
                (item, key) -> item.builtInRegistryHolder().is(key));
    }

    /** Sorted fluid IDs, including flowing variants explicitly present in the tag. */
    public static List<String> fluids(String tag) {
        return members(
                ForgeRegistries.FLUIDS,
                tag,
                Fluids.EMPTY,
                (fluid, key) -> fluid.builtInRegistryHolder().is(key));
    }

    private static <T> List<String> members(
            IForgeRegistry<T> registry, String tag, T empty, BiPredicate<T, TagKey<T>> bound) {
        if (tag == null || tag.indexOf(':') < 1) return List.of();
        var name = Chemiera.id(tag);
        if (name == null) return List.of();
        var tags = registry.tags();
        if (tags == null) return List.of();
        var key = tags.createTagKey(name);
        if (!tags.isKnownTagName(key)) return List.of();
        var result = new TreeSet<String>();
        for (var value : tags.getTag(key)) {
            // Forge can retain a tag's old forward list after its last defining pack was removed.
            if (value == empty || !bound.test(value, key)) continue;
            var id = registry.getKey(value);
            if (id != null) result.add(id.toString());
        }
        return List.copyOf(result);
    }
}
