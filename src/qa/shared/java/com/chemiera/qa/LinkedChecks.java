package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.data.LegacyMaterials;
import com.machinera.mhera.content.ChemicalReactionRecipe;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.industrial.WorkshopRecipeRegistry;
import java.util.Arrays;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/** Exercise actual, post-tag-reload host recipes and the native crafting manager. */
final class LinkedChecks {
    private LinkedChecks() {}

    private static void require(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why);
    }

    private static ChemicalReactionRecipe pool(String id) {
        var r = ChemicalReactionRecipes.byId("mhera:chemical_reaction/" + id);
        require(r != null, "Missing active recipe " + id);
        return r;
    }

    private static void craft(GameTestHelper t, String output, int count, String... names) {
        ItemStack[] data =
                Arrays.stream(names)
                        .map(id -> id.isBlank() ? ItemStack.EMPTY : Chemiera.stack(id, 1))
                        .toArray(ItemStack[]::new);
        var result = Recipes.grid(t.getLevel(), data);
        require(
                count == 0
                        ? result.isEmpty()
                        : result.getCount() == count
                                && Chemiera.itemId(result)
                                        .equals(LegacyMaterials.canonical(output)),
                "Crafting "
                        + output
                        + " expected "
                        + count
                        + ", got "
                        + result
                        + " with "
                        + Arrays.toString(names));
    }

    static void run(GameTestHelper t) {
        var all = ChemicalReactionRecipes.all();
        require(
                all.stream().map(ChemicalReactionRecipe::id).distinct().count() == all.size(),
                "Duplicate pool entries");
        for (String retired :
                List.of(
                        "heavy_water_enrichment",
                        "catalytic_biogas_cracking",
                        "slag_leaching",
                        "alkali_lithium_leaching",
                        "chlorine_precious_refining",
                        "creosote_coal_gasification",
                        "hydrodesulfurization_coking",
                        "chlorinated_carbon_fibre",
                        "biogas_steam_reforming_hydrogen",
                        "molten_salt_iridium_extraction",
                        "copper_acid_leaching",
                        "slag_acid_recovery",
                        "steel_pickling",
                        "chaff_saccharification",
                        "sugar_carbonization")) {
            require(
                    ChemicalReactionRecipes.byId("mhera:chemical_reaction/" + retired) == null,
                    "Retired recipe " + retired);
        }
        require(
                pool("sulfur_trioxide_hydration")
                        .fluidOutputs()
                        .get(0)
                        .fluidId()
                        .equals(LegacyMaterials.canonical("mhera:sulfuric_acid")),
                "Startup acid");
        require(
                pool("lead_acid_battery")
                        .itemInputs()
                        .get(0)
                        .idOrTag()
                        .equals("chera:dry_battery_pack"),
                "Old battery");
        require(pool("gypsum_from_calcite").fluidOutputs().size() == 2, "Missing CO2");
        require(
                pool("hydrolysate_ethanol").fluidOutputs().size() == 2,
                "Fermentation needs gas outlet");
        require(
                pool("vulcanized_rubber")
                        .itemOutputs()
                        .get(0)
                        .itemId()
                        .equals("chera:vulcanized_blank"),
                "Rubber chain");
        require(
                pool("construction_foam_slurry")
                        .itemOutputs()
                        .get(0)
                        .itemId()
                        .equals("chera:spent_tailings"),
                "Slag bypass");
        var wood =
                all.stream()
                        .filter(r -> r.id().startsWith("mhera:chemical_reaction/wood_pulp_paper"))
                        .toList();
        require(
                !wood.isEmpty()
                        && wood.stream()
                                .allMatch(
                                        r ->
                                                r.fluidOutputs().size() == 1
                                                        && r.fluidOutputs()
                                                                .get(0)
                                                                .fluidId()
                                                                .equals("chera:paper_pulp")),
                "Wood variants " + wood.size());
        require(
                (ChemicalReactionRecipes.byId("mhera:chemical_reaction/culture_ethanol") != null)
                        == Chemiera.eco(),
                "Culture condition");
        if (Chemiera.eco()) {
            var r =
                    ChemicalReactionRecipes.byId(
                            "ecera:chemical_reaction/bioleaching_slag_recovery");
            require(
                    r == null
                            || r.itemOutputs().stream()
                                    .noneMatch(o -> o.itemId().contains("lithium")),
                    "Eco slag bypass " + r);
        }
        var blast = WorkshopRecipeRegistry.recipesFor("blast_furnace");
        require(
                blast.stream()
                                .filter(
                                        r ->
                                                r.inputs().stream()
                                                        .anyMatch(
                                                                i ->
                                                                        i.id().startsWith(
                                                                                        "chera:carbon_")))
                                .count()
                        == (Chemiera.eco() ? 10 : 4),
                "Carbon charges " + blast);
        require(
                blast.stream()
                                .filter(r -> r.outputs().get(0).id().equals("chera:reduced_iron"))
                                .count()
                        == 4,
                "Missing reduction");
        require(
                WorkshopRecipeRegistry.recipesFor("centrifuge").stream()
                        .noneMatch(
                                r ->
                                        r.id().contains("quartz_to_small_lithium")
                                                || r.id().contains("slag_to_small_gold")),
                "Centrifuge bypass");
        require(
                ProcessingMachine.recipe("extractor", "minecraft:gunpowder") == null,
                "Sulfur loop");
        require(
                ProcessingMachine.recipe("compressor", "chera:washed_fiber").outputCount() == 12,
                "Paper yield");
        String coal = "mhera:coal_dust",
                red = "minecraft:redstone",
                cable = "mhera:insulated_copper_cable",
                bronze = "mhera:bronze_casing";
        String basic = "mhera:circuit",
                glow = "minecraft:glowstone_dust",
                lapis = "minecraft:lapis_lazuli";
        craft(t, "chera:pending_board", 1, red, glow, red, lapis, basic, lapis, red, glow, red);
        craft(t, "chera:pending_board", 1, red, lapis, red, glow, basic, glow, red, lapis, red);
        craft(t, "chera:pending_board", 1, "mhera:uu_matter", basic, glow, glow);
        String crystal = "mhera:lapotron_crystal",
                mfe = "mhera:mfe",
                shell = "mhera:advanced_machine";
        craft(
                t,
                "old mfsu",
                0,
                crystal,
                "mhera:advanced_circuit",
                crystal,
                crystal,
                mfe,
                crystal,
                crystal,
                shell,
                crystal);
        craft(
                t,
                "mhera:mfsu",
                1,
                crystal,
                "chera:integrated_board",
                crystal,
                crystal,
                mfe,
                crystal,
                crystal,
                shell,
                crystal);
        String module = "chera:replication_module",
                tele = "mhera:teleporter",
                hv = "mhera:hv_transformer";
        craft(
                t,
                "mhera:replicator",
                1,
                module,
                "mhera:reinforced_glass",
                module,
                tele,
                tele,
                tele,
                hv,
                mfe,
                hv);
        String ir = "mhera:iridium", boots = "mhera:rubber_boots";
        craft(
                t,
                "mhera:quantum_boots",
                1,
                ir,
                "mhera:nano_boots",
                ir,
                boots,
                crystal,
                boots,
                "",
                "chera:power_chip",
                "");
        craft(t, "carbon shortcut", 0, coal, coal, "", coal, coal);
        craft(t, "old single use", 0, cable, "", "", red, "", "", coal);
        craft(t, "mhera:single_use_battery", 5, cable, "", "", red, "", "", "chera:manganese_cell");
        craft(
                t,
                "chera:dry_battery_pack",
                1,
                cable,
                "",
                cable,
                bronze,
                "chera:lead_positive_mix",
                bronze,
                bronze,
                "mhera:lead_plate",
                bronze);
        craft(t, "chera:carbon_iron_charge", 1, "minecraft:iron_ingot", "chera:char_dust");
        craft(
                t,
                "mhera:lithium_iron_phosphate_battery",
                1,
                "mhera:carbon_plate",
                "mhera:advanced_circuit",
                "mhera:carbon_plate",
                "mhera:iron_plate",
                "mhera:lapotron_crystal",
                "mhera:iron_plate",
                "chera:lfp_cathode",
                "chera:lithium_cell_kit",
                "chera:lfp_cathode");
        MigrationChecks.run(t);
        LoggerFactory.getLogger("ChemieraQA")
                .info(
                        "CHERA-QA PASS linkage host={} active={} wood={} blast={} full IDs and crafting verified",
                        ChemicalReactionRecipes.builtin().size(),
                        all.size(),
                        wood.size(),
                        blast.size());
        t.succeed();
    }
}
