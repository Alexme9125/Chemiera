package com.chemiera.chera.compat;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.CatalystRule;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.api.RecoveryRule;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.machine.MachineLayout;
import com.chemiera.chera.machine.MachineRules;
import com.machinera.mhera.logistics.CellFamily;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Catalogue-bound viewer projection. Field operations are informational, never added to the process
 * queue.
 */
record ViewRecipe(
        String id,
        String machine,
        List<Ingredient> inputs,
        List<Ingredient> fixtures,
        List<Ingredient> outputs,
        int ticks,
        int fe,
        int heat,
        int pressure,
        String equation,
        int recovery) {
    static final int WIDTH = 160, HEIGHT = 87;

    String viewerPath() {
        return id.replace(':', '/');
    }

    private static List<Catalog.Process> source;
    private static Map<String, List<ViewRecipe>> categories;
    private static boolean ecology;
    private static Gameplay.State rules;

    /** Recompute viewer data after host material selection or a new catalogue snapshot. */
    static synchronized Map<String, List<ViewRecipe>> categories() {
        var current = Catalog.processes();
        if (current != source || ecology != Chemiera.eco() || Gameplay.current() != rules) {
            rules = Gameplay.current();
            categories = load(current);
            source = current;
            ecology = Chemiera.eco();
        }
        return categories;
    }

    /** A bucket or registered named cell holds 1000 mB when full. */
    record Vessel(String shell, String filled) {}

    record Ingredient(Part part, boolean fluid, String role, String alternative) {
        Ingredient(Part part, boolean fluid, String role) {
            this(part, fluid, role, null);
        }

        boolean matches(String key) {
            String id = part.id();
            return id.equals(key)
                    || (alternative != null && alternative.equals(key))
                    || fluid
                            && ((id + "_bucket").equals(key)
                                    || id.equals(CellFamily.fluidForNamedCell(key)));
        }

        List<Vessel> vessels() {
            if (!fluid) return List.of();
            var options = new ArrayList<Vessel>();
            var bucket = Chemiera.fluid(part.id()).getBucket();
            if (bucket != null && bucket != Items.AIR)
                options.add(new Vessel("minecraft:bucket", Chemiera.itemId(new ItemStack(bucket))));
            for (var family : CellFamily.values()) {
                String cell = CellFamily.namedCellIdForFluid(family, part.id());
                if (cell != null && Chemiera.item(cell) != Items.AIR)
                    options.add(new Vessel(CellFamily.normalizeId(family.emptyPath()), cell));
            }
            return List.copyOf(options);
        }

        Component annotation() {
            if (role.equals("catalyst")) {
                var rule = CatalystRule.find(part.id());
                if (rule != null)
                    return Component.translatable("gui.chera.advanced", rule.batches());
            }
            if (!role.isEmpty()) return Component.translatable("gui.chera." + role);
            return Component.literal(
                    part.bonus() == 0
                            ? part.oddsLabel()
                            : "×" + part.amount() + " " + part.oddsLabel());
        }
    }

    private static Ingredient item(String name, int count, String role) {
        return new Ingredient(new Part(name, count, 10000), false, role);
    }

    private static List<Ingredient> ingredients(Catalog.Process process, boolean input) {
        var items = input ? process.itemsIn() : process.itemsOut();
        var fluids = input ? process.fluidsIn() : process.fluidsOut();
        var parts = new ArrayList<Ingredient>();
        items.forEach(
                part ->
                        parts.add(
                                new Ingredient(
                                        part,
                                        false,
                                        "",
                                        input ? process.alternative(part) : null)));
        fluids.forEach(part -> parts.add(new Ingredient(part, true, "")));
        return List.copyOf(parts);
    }

    private static Map<String, List<ViewRecipe>> load(List<Catalog.Process> source) {
        var recipes = new LinkedHashMap<String, List<ViewRecipe>>();
        for (var p : source) {
            if (p.eco() && !Chemiera.eco()) continue;
            var upgrades = new ArrayList<Ingredient>();
            if (!p.catalyst().isEmpty()) upgrades.add(item(p.catalyst(), 1, "catalyst"));
            if (MachineLayout.of(p.machine()).expandable()) {
                if (p.fluidsIn().size() > 2 || p.fluidsOut().size() > 2)
                    upgrades.add(item("mhera:fluid_tank_expansion_upgrade", 1, "tank_upgrade"));
                if (com.chemiera.chera.ProcessData.needsTray(p))
                    upgrades.add(item("mhera:item_tray_upgrade", 1, "tray_upgrade"));
            }
            var batch =
                    new ViewRecipe(
                            p.id(),
                            p.machine(),
                            ingredients(p, true),
                            List.copyOf(upgrades),
                            ingredients(p, false),
                            p.ticks(),
                            p.fe(),
                            p.heat(),
                            p.pressure(),
                            p.equation(),
                            0);
            recipes.computeIfAbsent(p.machine(), key -> new ArrayList<>()).add(batch);
        }
        recipes.put(
                "drilling_rig",
                List.of(
                        new ViewRecipe(
                                "drilling",
                                "drilling_rig",
                                List.of(
                                        item("mhera:mining_pipe", 8, ""),
                                        item("chera:drilling_mud", 1, "")),
                                List.of(),
                                List.of(),
                                600,
                                96,
                                0,
                                0,
                                "",
                                0)));
        // The smallest withdrawal is 1 mB. The rate varies with the field and number of pumps.
        var pumps = new ArrayList<ViewRecipe>();
        pumps.add(
                new ViewRecipe(
                        "pumping",
                        "pumpjack",
                        List.of(),
                        List.of(),
                        List.of(
                                new Ingredient(
                                        new Part("chera:crude_oil", 1, 10000),
                                        true,
                                        "variable_rate")),
                        1,
                        64,
                        0,
                        0,
                        "",
                        0));
        Gameplay.current().recovery().values().stream()
                .sorted(RecoveryRule.ORDER)
                .forEach(
                        method -> {
                            var inputs = new ArrayList<Ingredient>();
                            if (!method.item().isEmpty())
                                inputs.add(item(method.materialItem(), method.count(), ""));
                            if (!method.fluid().isEmpty())
                                inputs.add(
                                        new Ingredient(
                                                new Part(
                                                        method.materialFluid(),
                                                        method.amount(),
                                                        10000),
                                                true,
                                                ""));
                            String key =
                                    RecoveryRule.legacyBit(method.id()) != 0
                                            ? method.id().substring(6)
                                            : method.id();
                            pumps.add(
                                    new ViewRecipe(
                                            "recovery_" + key,
                                            "pumpjack",
                                            List.copyOf(inputs),
                                            List.of(),
                                            List.of(),
                                            method.ticks(),
                                            method.fePerTick(),
                                            0,
                                            0,
                                            "",
                                            method.percent()));
                        });
        recipes.put("pumpjack", pumps);
        recipes.replaceAll((key, batches) -> List.copyOf(batches));
        return Collections.unmodifiableMap(recipes);
    }

    static Component title(String path) {
        return MachineRules.title(path);
    }

    Component info() {
        if (recovery > 0) return Component.translatable("gui.chera.recovery", recovery + "%");
        if (machine.equals("drilling_rig")) return Component.translatable("gui.chera.drill_site");
        if (machine.equals("pumpjack")) return Component.translatable("gui.chera.variable_rate");
        return equation.isBlank()
                ? Component.literal((long) ticks * fe + " FE")
                : Component.literal(equation);
    }

    Component power() {
        return Component.literal(
                fe
                        + " FE/t   "
                        + ticks
                        + " t"
                        + (heat > 0 ? "   T " + heat : "")
                        + (pressure > 0 ? "   P " + pressure : ""));
    }

    List<Component> details() {
        var lines = new ArrayList<Component>();
        lines.add(info());
        for (var product : outputs) {
            if (product.part().bonus() > 0) {
                lines.add(
                        Chemiera.stack(product.part().id(), 1)
                                .getHoverName()
                                .copy()
                                .append(" ")
                                .append(product.annotation()));
            }
        }
        if (recovery > 0) lines.add(Component.translatable("gui.chera.pumpjack_help"));
        if (heat > 0) lines.add(Component.translatable("gui.chera.heat", heat));
        if (pressure > 0) lines.add(Component.translatable("gui.chera.pressure", pressure));
        lines.add(Component.literal(fe + " FE/t × " + ticks + " t = " + (long) ticks * fe + " FE"));
        return lines;
    }

    /** Ingredient groups span at most three rows. Auxiliary tools occupy their own column. */
    static int x(int group, int i, int size) {
        if (group == 1) return 71;
        return (group == 0 ? 2 : 102) + 19 * (i % 3) + (3 - Math.min(3, size)) * 19 / 2;
    }

    static int y(int group, int i, int size) {
        int rows = group == 1 ? size : (size + 2) / 3;
        return 2 + (3 - rows) * 19 / 2 + 19 * (group == 1 ? i : i / 3);
    }
}
