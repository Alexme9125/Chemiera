package com.chemiera.chera;

import java.util.List;
import java.util.TreeSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;

/** Reads the currently bound server tags. Call after the server's tag update event. */
public final class MaterialTags {
    private MaterialTags() {}

    /** Sorted item IDs for a namespaced tag without '#'. Unknown tags return an empty list. */
    public static List<String> items(String tag) {
        return members(BuiltInRegistries.ITEM, tag, Items.AIR);
    }

    /** Sorted fluid IDs, including flowing variants explicitly present in the tag. */
    public static List<String> fluids(String tag) {
        return members(BuiltInRegistries.FLUID, tag, Fluids.EMPTY);
    }

    private static <T> List<String> members(Registry<T> registry, String tag, T empty) {
        if (tag == null || tag.indexOf(':') < 1) return List.of();
        var name = Chemiera.id(tag);
        if (name == null) return List.of();
        var key = TagKey.create(registry.key(), name);
        var result = new TreeSet<String>();
        for (var holder : registry.getTagOrEmpty(key)) {
            if (!holder.is(key)) continue;
            var value = holder.value();
            if (value == empty) continue;
            var id = registry.getKey(value);
            if (id != null) result.add(id.toString());
        }
        return List.copyOf(result);
    }
}
