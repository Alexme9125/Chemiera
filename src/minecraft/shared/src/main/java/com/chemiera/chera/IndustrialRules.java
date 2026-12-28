package com.chemiera.chera;

import com.chemiera.chera.data.LegacyMaterials;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipe.FluidAmount;
import com.machinera.mhera.content.ChemicalReactionRecipe.ItemIngredient;
import com.machinera.mhera.content.ChemicalReactionRecipe.ItemOutput;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.HeatTier;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.industrial.WorkshopIngredient;
import com.machinera.mhera.industrial.WorkshopOutput;
import com.machinera.mhera.industrial.WorkshopRecipe;
import com.machinera.mhera.industrial.WorkshopRecipeRegistry;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;

/** Chemiera-owned changes to shipped recipes. Loaded once after host materials are resolved. */
public final class IndustrialRules {
    private static final String PAPER = "mhera:chemical_reaction/wood_pulp_paper";
    private static final String SLAG = "ecera:chemical_reaction/bioleaching_slag_recovery";
    private static final String BLAST = "blast_furnace";
    private static final String GAS = "mhera:mhera_recipes/blast_furnace/";
    private static final Map<String, String> RETIRED =
            Map.of(
                    "centrifuge/quartz_to_small_lithium_dust", "lithium",
                    "centrifuge/slag_to_small_gold_dust", "tailings",
                    "extractor/gunpowder_to_sulfur_dust", "sulfur");
    private static final Map<String, String> CHARGES =
            Map.of(
                    "iron_ingot", "chera:carbon_iron_charge",
                    "dusts_iron", "chera:carbon_dust_charge",
                    "crushed_iron", "chera:carbon_crushed_charge");
    private static volatile IndustrialRules legacy;

    /** A route for an old machine's held batch. No fallback is injected into a modern host. */
    public static String legacyHint(String id) {
        var rules = legacy;
        return rules == null ? "" : rules.hints.getOrDefault(id, "");
    }

    private final Map<String, ChemicalReactionRecipe> originals = new LinkedHashMap<>();
    private final Map<String, ChemicalReactionRecipe> replacements = new LinkedHashMap<>();
    private final Map<String, ChemicalReactionRecipe> additions = new LinkedHashMap<>();
    private final Map<String, String> hints = new LinkedHashMap<>();
    private final Set<String> retired = new HashSet<>();

    private static String key(String route) {
        return "guide.chera.route." + route;
    }

    private IndustrialRules() {
        try (var reader =
                new BufferedReader(
                        new InputStreamReader(
                                Objects.requireNonNull(
                                        IndustrialRules.class.getResourceAsStream(
                                                "/chera/industrial-overrides.tsv")),
                                StandardCharsets.UTF_8))) {
            reader.readLine();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] c = line.split("\t", -1);
                if (c.length != 11) throw new IllegalArgumentException("Bad override " + line);
                var recipe = read(c);
                String id = recipe.id();
                switch (c[0]) {
                    case "expect", "retire" -> {
                        if (originals.putIfAbsent(id, recipe) != null)
                            throw new IllegalStateException("Duplicate rule " + id);
                        hints.put(id, key(c[1]));
                        if (c[0].equals("retire")) retired.add(id);
                    }
                    case "replace" -> {
                        if (!originals.containsKey(id)
                                || replacements.putIfAbsent(id, recipe) != null)
                            throw new IllegalStateException("Unpaired rule " + id);
                    }
                    case "legacy", "add" -> additions.put(id, recipe);
                    default -> throw new IllegalArgumentException("Unknown recipe action " + c[0]);
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        if (originals.size() != replacements.size() + retired.size())
            throw new IllegalStateException("Incomplete recipe list");
        Set<String> nativeIds = new HashSet<>();
        for (var recipe : ChemicalReactionRecipes.builtin()) nativeIds.add(recipe.id());
        // The 35-entry game predates the reactor panel and used a different definition
        // under the same ID. Keep its follow-up playable, without matching new worlds.
        if (nativeIds.contains("mhera:chemical_reaction/deep_heavy_water_enrichment")) {
            ChemicalReactionRecipes.builtin().stream()
                    .filter(r -> r.id().equals("mhera:chemical_reaction/heavy_water_enrichment"))
                    .findFirst()
                    .ifPresent(
                            old -> {
                                originals.put(old.id(), old);
                                String id = "chera:chemical_reaction/legacy_isotope_module";
                                additions.put(
                                        id,
                                        new ChemicalReactionRecipe(
                                                id,
                                                List.of(new FluidAmount("minecraft:water", 1000)),
                                                List.of(
                                                        new ItemIngredient("minecraft:redstone", 4),
                                                        new ItemIngredient(
                                                                "mhera:steel_casing", 1)),
                                                old.fluidOutputs(),
                                                old.itemOutputs(),
                                                old.duration(),
                                                old.energyPerTick(),
                                                List.of(),
                                                old.heatTier()));
                            });
        }
        // Older menus have no extra pages. One exact, versioned tag represents all
        // supported logs without exhausting their numeric choice space.
        if (!nativeIds.contains(PAPER))
            replacements.put(PAPER, variant(replacements.get(PAPER), PAPER, "#chera:pulp_logs"));
        additions.keySet().removeAll(nativeIds);
        replacements.forEach(
                (id, recipe) -> {
                    if (!nativeIds.contains(id) && id.startsWith("mhera:"))
                        additions.put(id, recipe);
                });
        RETIRED.forEach(
                (id, route) -> {
                    hints.put(id, key(route));
                    retired.add(id);
                });
        for (String gas : List.of("air", "oxygen", "natural_gas", "water_gas")) {
            boolean eco = gas.contains("gas");
            for (String iron : CHARGES.keySet()) {
                if (!eco && iron.equals("crushed_iron")) continue;
                String id = (eco ? GAS : "blast_furnace/") + iron + "_" + gas + "_to_steel_ingot";
                hints.put(id, key("steel"));
            }
        }
        for (String iron : List.of("iron_ore", "raw_iron", "crushed_iron", "purified_iron"))
            hints.put("blast_furnace/" + iron + "_hydrogen_to_steel_ingot", key("reduction"));
    }

    private static List<FluidAmount> fluids(String spec) {
        var result = new ArrayList<FluidAmount>();
        for (String term : spec.split(","))
            if (!term.isBlank()) {
                String[] p = term.split("@");
                result.add(
                        new FluidAmount(LegacyMaterials.canonical(p[0]), Integer.parseInt(p[1])));
            }
        return result;
    }

    private static ChemicalReactionRecipe read(String[] c) {
        var inputs = new ArrayList<ItemIngredient>();
        var outputs = new ArrayList<ItemOutput>();
        for (String term : c[4].split(","))
            if (!term.isBlank()) {
                String[] p = term.split("@");
                inputs.add(
                        new ItemIngredient(
                                LegacyMaterials.canonical(p[0]), Integer.parseInt(p[1])));
            }
        for (String term : c[6].split(","))
            if (!term.isBlank()) {
                String[] p = term.split("@");
                outputs.add(
                        new ItemOutput(LegacyMaterials.canonical(p[0]), Integer.parseInt(p[1])));
            }
        return new ChemicalReactionRecipe(
                c[2],
                fluids(c[3]),
                inputs,
                fluids(c[5]),
                outputs,
                Integer.parseInt(c[7]),
                Integer.parseInt(c[8]),
                c[10].equals("-") ? List.of() : List.of(c[10].split(",")),
                HeatTier.byId(c[9]));
    }

    private static String canonicalTag(String tag) {
        return tag.replace("#forge:", "#c:")
                .replace("#c:sands/normal", "#c:sand")
                .replace("#c:sands", "#c:sand")
                .replace("#c:gravels", "#c:gravel");
    }

    private static boolean same(ChemicalReactionRecipe a, ChemicalReactionRecipe b) {
        if (a == null
                || !a.id().equals(b.id())
                || a.duration() != b.duration()
                || a.energyPerTick() != b.energyPerTick()
                || a.heatTier() != b.heatTier()
                || !a.fluidInputs().equals(b.fluidInputs())
                || !a.fluidOutputs().equals(b.fluidOutputs())
                || !a.itemOutputs().equals(b.itemOutputs())
                || a.itemInputs().size() != b.itemInputs().size()
                || !a.requiredMods().equals(b.requiredMods())) return false;
        for (int n = 0; n < a.itemInputs().size(); n++) {
            var x = a.itemInputs().get(n);
            var y = b.itemInputs().get(n);
            String left = canonicalTag(x.idOrTag()), right = canonicalTag(y.idOrTag());
            if (x.count() != y.count()
                    || !left.equals(right)
                            && !(a.id().equals(SLAG)
                                    && left.equals("minecraft:gravel")
                                    && right.equals("#c:gravel"))) return false;
        }
        return true;
    }

    private static ChemicalReactionRecipe variant(ChemicalReactionRecipe r, String id, String log) {
        var inputs =
                r.itemInputs().stream()
                        .map(
                                p ->
                                        p.idOrTag().equals("minecraft:oak_log")
                                                ? new ItemIngredient(log, p.count())
                                                : p)
                        .toList();
        return new ChemicalReactionRecipe(
                id,
                r.fluidInputs(),
                inputs,
                r.fluidOutputs(),
                r.itemOutputs(),
                r.duration(),
                r.energyPerTick(),
                r.requiredMods(),
                r.heatTier());
    }

    private ChemicalReactionRecipe transform(ChemicalReactionRecipe actual) {
        String id = actual.id();
        if (id.startsWith(PAPER + "_")) {
            String suffix = id.substring(PAPER.length() + 1);
            String log = (suffix.contains("rubber_") ? "mhera:" : "minecraft:") + suffix;
            return same(variant(originals.get(PAPER), id, log), actual)
                    ? variant(replacements.get(PAPER), id, log)
                    : actual;
        }
        if (!same(originals.get(id), actual)) return actual;
        return replacements.get(id);
    }

    private WorkshopRecipe workshop(String machine, WorkshopRecipe r) {
        String id = r.id();
        if (RETIRED.containsKey(id) && r.inputs().size() == 1 && !r.outputs().isEmpty()) {
            String out = r.outputs().get(0).id();
            if ((id.equals("centrifuge/quartz_to_small_lithium_dust")
                            && out.equals("mhera:small_lithium_dust")
                            && r.inputs().get(0).count() == 2)
                    || (id.equals("centrifuge/slag_to_small_gold_dust")
                            && out.equals("mhera:small_gold_dust")
                            && r.inputs().get(0).id().equals("mhera:slag"))
                    || (id.equals("extractor/gunpowder_to_sulfur_dust")
                            && out.equals("mhera:sulfur_dust")
                            && r.inputs().get(0).id().endsWith("gunpowder"))) return null;
        }
        if (!machine.equals(BLAST)
                || !hints.containsKey(id)
                || r.inputs().size() != 2
                || r.inputs().get(1).count() != 1
                || !r.outputs()
                        .equals(
                                List.of(
                                        new WorkshopOutput("mhera:steel_ingot", 1),
                                        new WorkshopOutput("mhera:slag", 1)))) return r;
        var gas = r.inputs().get(0);
        String name = gas.id().substring(gas.id().indexOf(':') + 1);
        if (!id.endsWith("_" + name + "_to_steel_ingot")
                || gas.count() != r.requirement("duration")
                || r.requirement("fluid") != 1) return r;
        if (name.equals("hydrogen"))
            return new WorkshopRecipe(
                    id,
                    r.inputs(),
                    List.of(
                            new WorkshopOutput("chera:reduced_iron", 1),
                            new WorkshopOutput("chera:spent_tailings", 1)),
                    r.requirements());
        String stem = id.substring(id.lastIndexOf('/') + 1);
        for (var e : CHARGES.entrySet()) {
            if (stem.equals(e.getKey() + "_" + name + "_to_steel_ingot"))
                return new WorkshopRecipe(
                        id,
                        List.of(gas, new WorkshopIngredient(e.getValue(), 1)),
                        r.outputs(),
                        r.requirements());
        }
        return r;
    }

    static void install() {
        var rules = new IndustrialRules();
        boolean current;
        try {
            // A single optional API probe keeps the release compatible with both earlier 4.x hosts.
            var api = Class.forName("com.machinera.mhera.content.IndustrialRecipeOverrides");
            api.getMethod(
                            "install",
                            String.class,
                            UnaryOperator.class,
                            BiFunction.class,
                            Map.class,
                            Set.class)
                    .invoke(
                            null,
                            "chera",
                            (UnaryOperator<ChemicalReactionRecipe>) rules::transform,
                            (BiFunction<String, WorkshopRecipe, WorkshopRecipe>) rules::workshop,
                            rules.hints,
                            rules.retired);
            current = true;
        } catch (ClassNotFoundException oldHost) {
            current = false;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Incompatible Machinera recipe interface", ex);
        }
        ChemicalReactionRecipes.registerAddon(List.copyOf(rules.additions.values()));
        ProcessingMachine.registerRecipeFilter(
                (m, r) ->
                        !(m.equals("extractor")
                                && r.output().equals("mhera:sulfur_dust")
                                && (r.input().equals("minecraft:gunpowder")
                                        || r.input().equals("#forge:gunpowder")
                                        || r.input().equals("#c:gunpowder"))));
        machine("metal_former_extruding", "spinning_pitch", 1, "chera:pitch_fiber", 1);
        machine("compressor", "washed_fiber", 4, "minecraft:paper", 12);
        if (!current) {
            legacy = rules;
            WorkshopRecipeRegistry.registerFilter(
                    (m, r) -> r.id().startsWith("chera:") || rules.workshop(m, r) == r);
        }
        WorkshopRecipeRegistry.invalidateCache();
    }

    private static void machine(String machine, String input, int n, String output, int count) {
        String in = "chera:" + input;
        WorkshopRecipeRegistry.registerAddon(
                machine,
                new WorkshopRecipe(
                        "chera:" + machine + "/" + input,
                        List.of(new WorkshopIngredient(in, n)),
                        List.of(new WorkshopOutput(output, count))));
        ProcessingMachine.registerAddon(
                machine, new ProcessingMachine.Recipe(in, n, output, count));
    }

    /** Applies the same table on legacy hosts after they finish their own tag/pruning pass. */
    static void afterTags() {
        var rules = legacy;
        if (rules == null) return;
        var catalogue = new ArrayList<ChemicalReactionRecipe>();
        for (var actual : ChemicalReactionRecipes.all()) {
            var update = rules.transform(actual);
            if (update == null) {
                // The earlier host only exposes a guarded overlay. An absent namespace is pruned
                // by its live presence filter, including for the ID and numeric menu lookups.
                update =
                        new ChemicalReactionRecipe(
                                actual.id(),
                                actual.fluidInputs(),
                                actual.itemInputs(),
                                actual.fluidOutputs(),
                                actual.itemOutputs(),
                                actual.duration(),
                                actual.energyPerTick(),
                                List.of("chera_retired"),
                                actual.heatTier());
            }
            catalogue.add(update);
        }
        for (var r : ChemicalReactionRecipes.builtin()) {
            if (rules.retired.contains(r.id())
                    && catalogue.stream().noneMatch(t -> t.id().equals(r.id())))
                catalogue.add(
                        new ChemicalReactionRecipe(
                                r.id(),
                                r.fluidInputs(),
                                r.itemInputs(),
                                r.fluidOutputs(),
                                r.itemOutputs(),
                                r.duration(),
                                r.energyPerTick(),
                                List.of("chera_retired"),
                                r.heatTier()));
        }
        ChemicalReactionRecipes.applyDatapack(catalogue);
        var converted = new ArrayList<WorkshopRecipe>();
        for (String gas : List.of("air", "oxygen", "natural_gas", "water_gas")) {
            boolean eco = gas.contains("gas");
            if (eco && !Chemiera.eco()) continue;
            int amount =
                    switch (gas) {
                        case "air" -> 4000;
                        case "oxygen" -> 800;
                        case "natural_gas" -> 300;
                        default -> 1200;
                    };
            for (String iron : CHARGES.keySet().stream().sorted().toList()) {
                if (!eco && iron.equals("crushed_iron")) continue;
                converted.add(
                        new WorkshopRecipe(
                                "chera:blast_furnace/" + iron + "_" + gas,
                                List.of(
                                        new WorkshopIngredient(
                                                (eco ? "ecera:" : "mhera:") + gas, amount),
                                        new WorkshopIngredient(CHARGES.get(iron), 1)),
                                List.of(
                                        new WorkshopOutput("mhera:steel_ingot", 1),
                                        new WorkshopOutput("mhera:slag", 1)),
                                Map.of("duration", amount, "fluid", 1)));
            }
        }
        for (String iron :
                List.of(
                        "#forge:ores/iron",
                        "#forge:raw_materials/iron",
                        "mhera:crushed_iron",
                        "mhera:purified_iron")) {
            int amount = iron.endsWith("purified_iron") ? 150 : 200;
            converted.add(
                    new WorkshopRecipe(
                            "chera:blast_furnace/reduce_" + converted.size(),
                            List.of(
                                    new WorkshopIngredient("mhera:hydrogen", amount),
                                    new WorkshopIngredient(iron, 1)),
                            List.of(
                                    new WorkshopOutput("chera:reduced_iron", 1),
                                    new WorkshopOutput("chera:spent_tailings", 1)),
                            Map.of("duration", amount, "fluid", 1)));
        }
        WorkshopRecipeRegistry.replaceDynamicRecipes("chera:legacy", BLAST, converted);
    }
}
