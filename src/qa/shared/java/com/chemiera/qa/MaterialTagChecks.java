package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.MaterialTags;
import com.chemiera.chera.data.Catalog;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import org.slf4j.LoggerFactory;

/** Checks real registry membership after installing and removing the fieldwork pack. */
final class MaterialTagChecks {
    private MaterialTagChecks() {}

    private static void require(boolean ok, String failure) {
        if (!ok) throw new IllegalStateException("Chemiera material tags: " + failure);
    }

    private static void exact(String name, List<String> actual, TreeSet<String> expected) {
        require(
                actual.equals(List.copyOf(expected)),
                name + " expected " + expected + ", got " + actual);
    }

    static void run(GameTestHelper test) {
        require(test.getLevel().getServer().isSameThread(), "off the server thread");
        require(
                MaterialTags.items("fieldwork:stone_items")
                        .equals(List.of("minecraft:cobblestone", "minecraft:stone")),
                "wrong dynamic item tag");
        require(
                MaterialTags.fluids("fieldwork:wash_water").equals(List.of("minecraft:water")),
                "explicit source-only fluid acquired a flowing variant");
        require(
                MaterialTags.fluids("fieldwork:stone_items").isEmpty()
                        && MaterialTags.items("fieldwork:wash_water").isEmpty(),
                "item and fluid registries mixed");
        require(
                MaterialTags.items("minecraft:logs").contains("minecraft:oak_log"),
                "missing vanilla logs");
        require(
                MaterialTags.fluids("minecraft:water")
                        .containsAll(List.of("minecraft:water", "minecraft:flowing_water")),
                "incomplete vanilla water tag");
        require(
                MaterialTags.items("chera:ingots").contains("chera:nickel_ingot")
                        && !MaterialTags.items("chera:ingots")
                                .contains("chera:nickel_copper_concentrate"),
                "ingots mixed with ore processing intermediates");
        require(
                MaterialTags.items("chera:catalysts").contains("chera:advanced_metal_catalyst")
                        && !MaterialTags.items("chera:catalysts")
                                .contains("chera:spent_advanced_metal_catalyst")
                        && MaterialTags.items("chera:spent_catalysts")
                                .contains("chera:spent_advanced_metal_catalyst"),
                "active and spent catalysts mixed");
        var buckets = new TreeSet<String>();
        var cells = new TreeSet<String>();
        int checked = 0;
        for (var row : Catalog.entries()) {
            if (!row.kind().equals("fluid")) continue;
            var key = row.id();
            var leaf = key.startsWith("legacy_") ? key.substring(7) : key;
            var pair = new TreeSet<>(List.of("chera:" + key, "chera:flowing_" + key));
            var filled =
                    new TreeSet<>(List.of("chera:" + key + "_bucket", "chera:" + key + "_cell"));
            if (!leaf.equals(key)) {
                for (String prefix : List.of("", "flowing_")) {
                    String fluid = "mhera:" + prefix + leaf;
                    if (Chemiera.fluid(fluid) != Fluids.EMPTY) pair.add(fluid);
                }
                for (String suffix : List.of("_bucket", "_cell")) {
                    String item = "mhera:" + leaf + suffix;
                    if (Chemiera.item(item) != Items.AIR) filled.add(item);
                }
            }
            exact("fluid " + leaf, MaterialTags.fluids("chera:" + leaf), pair);
            exact("container " + leaf, MaterialTags.items("chera:containers/" + leaf), filled);
            for (var item : filled) (item.endsWith("_bucket") ? buckets : cells).add(item);
            checked++;
        }
        exact("buckets", MaterialTags.items("chera:buckets"), buckets);
        exact("cells", MaterialTags.items("chera:fluid_cells"), cells);
        var fuels = new TreeSet<String>();
        for (String fluid : List.of("diesel", "synthetic_diesel", "biodiesel", "premium_fuel")) {
            fuels.add("chera:" + fluid);
            fuels.add("chera:flowing_" + fluid);
        }
        exact("fuels", MaterialTags.fluids("chera:fuels"), fuels);
        var eco = new TreeSet<String>();
        if (Chemiera.eco()) {
            for (String fluid : List.of("water_gas", "natural_gas", "culture_medium")) {
                eco.add("ecera:" + fluid);
                eco.add("ecera:flowing_" + fluid);
            }
        }
        exact("Ecolera", MaterialTags.fluids("chera:ecolera_inputs"), eco);
        var gypsum = new TreeSet<>(List.of("chera:legacy_gypsum_dust"));
        if (Chemiera.item("mhera:gypsum_dust") != Items.AIR) gypsum.add("mhera:gypsum_dust");
        exact("retained gypsum", MaterialTags.items("chera:gypsum_dusts"), gypsum);
        LoggerFactory.getLogger("ChemieraQA")
                .info(
                        "CHERA-QA PASS material_tags {} fluid pairs, {} buckets, {} cells, {} optional fluids",
                        checked,
                        buckets.size(),
                        cells.size(),
                        eco.size());
    }

    static void removed() {
        require(
                MaterialTags.items("fieldwork:stone_items").isEmpty()
                        && MaterialTags.fluids("fieldwork:wash_water").isEmpty(),
                "unloaded pack left stale tag members");
        require(!MaterialTags.fluids("chera:fuels").isEmpty(), "base fuel tag lost on removal");
        LoggerFactory.getLogger("ChemieraQA")
                .info("CHERA-QA PASS material_tags_removed no stale members");
    }
}
