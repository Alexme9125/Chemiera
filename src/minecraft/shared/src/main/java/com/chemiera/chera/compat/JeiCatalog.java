package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.MachineRule;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.machine.MachineRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.advanced.ISimpleRecipeManagerPlugin;
import net.minecraft.world.level.material.Fluid;

/** JEI owns the fixed category definitions. All typed queries read one complete live index. */
final class JeiCatalog {
    static final String PROFILES = "machine_profiles";
    private volatile Snapshot data;
    private final IIngredientTypeWithSubtypes<Fluid, ?> fluidType;

    JeiCatalog(IIngredientTypeWithSubtypes<Fluid, ?> fluidType) {
        this.fluidType = fluidType;
        refresh();
    }

    static List<String> paths() {
        var paths = new ArrayList<String>();
        for (var entry : Catalog.entries())
            if (entry.kind().equals("machine")) paths.add(entry.id());
        paths.add(PROFILES);
        return paths;
    }

    static String icon(String path) {
        return PROFILES.equals(path) ? MachineRule.FRAME : MachineRules.icon(path);
    }

    static String section(ViewRecipe recipe) {
        return recipe.machine().contains(":") ? PROFILES : recipe.machine();
    }

    private record Snapshot(
            Map<String, List<ViewRecipe>> source,
            Map<String, Rows> groups,
            Map<String, ViewRecipe> byId) {}

    private record Rows(
            List<ViewRecipe> all,
            Map<String, List<ViewRecipe>> in,
            Map<String, List<ViewRecipe>> out) {
        static final Rows EMPTY = new Rows(List.of(), Map.of(), Map.of());

        static Rows prepare(String path, List<ViewRecipe> recipes) {
            var in = new Index();
            var out = new Index();
            for (var row : recipes) {
                in.add("i/" + icon(path), row);
                if (PROFILES.equals(path)) in.add("i/" + MachineRules.icon(row.machine()), row);
                in.add(row.inputs(), row);
                in.add(row.fixtures(), row);
                out.add(row.outputs(), row);
            }
            return new Rows(List.copyOf(recipes), in.freeze(), out.freeze());
        }
    }

    // Item and fluid names may coincide. Include filled containers in the same roles as the fluid.
    private static final class Index {
        private final Map<String, LinkedHashSet<ViewRecipe>> rows = new HashMap<>();

        void add(String key, ViewRecipe row) {
            rows.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(row);
        }

        void add(List<ViewRecipe.Ingredient> ingredients, ViewRecipe row) {
            for (var input : ingredients) {
                add((input.fluid() ? "f/" : "i/") + input.part().id(), row);
                if (input.alternative() != null) add("i/" + input.alternative(), row);
                if (input.fluid())
                    for (var vessel : input.vessels()) add("i/" + vessel.filled(), row);
            }
        }

        Map<String, List<ViewRecipe>> freeze() {
            var result = new HashMap<String, List<ViewRecipe>>();
            rows.forEach((key, values) -> result.put(key, List.copyOf(values)));
            return Map.copyOf(result);
        }
    }

    boolean refresh() {
        var current = ViewRecipe.categories();
        if (data != null && current == data.source) return false;
        var categories = new LinkedHashMap<String, List<ViewRecipe>>();
        var byId = new HashMap<String, ViewRecipe>();
        for (var batches : current.values())
            for (var row : batches) {
                categories.computeIfAbsent(section(row), k -> new ArrayList<>()).add(row);
                byId.put(row.id(), row);
            }
        var ready = new HashMap<String, Rows>();
        categories.forEach((path, all) -> ready.put(path, Rows.prepare(path, all)));
        data = new Snapshot(current, Map.copyOf(ready), Map.copyOf(byId));
        return true;
    }

    ViewRecipe find(String id) {
        return data.byId.get(id);
    }

    private Rows rows(String path) {
        return data.groups.getOrDefault(path, Rows.EMPTY);
    }

    ISimpleRecipeManagerPlugin<ViewRecipe> queries(String path) {
        return new ISimpleRecipeManagerPlugin<>() {
            @Override
            public boolean isHandledInput(ITypedIngredient<?> value) {
                return rows(path).in.containsKey(key(value));
            }

            @Override
            public boolean isHandledOutput(ITypedIngredient<?> value) {
                return rows(path).out.containsKey(key(value));
            }

            @Override
            public List<ViewRecipe> getRecipesForInput(ITypedIngredient<?> value) {
                return rows(path).in.getOrDefault(key(value), List.of());
            }

            @Override
            public List<ViewRecipe> getRecipesForOutput(ITypedIngredient<?> value) {
                return rows(path).out.getOrDefault(key(value), List.of());
            }

            @Override
            public List<ViewRecipe> getAllRecipes() {
                return rows(path).all;
            }
        };
    }

    private String key(ITypedIngredient<?> value) {
        var stack = value.getItemStack().orElse(null);
        if (stack != null && !stack.isEmpty()) return "i/" + Chemiera.itemId(stack);
        return fluid(value, fluidType);
    }

    private static <T> String fluid(
            ITypedIngredient<?> value, IIngredientTypeWithSubtypes<Fluid, T> type) {
        var fluid = value.getIngredient(type).map(type::getBase).orElse(null);
        return fluid == null ? "" : "f/" + Chemiera.fluidId(fluid);
    }
}
