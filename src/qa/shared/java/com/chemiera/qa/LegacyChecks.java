package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.LegacyStock;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.LegacyMaterials;
import com.chemiera.chera.gear.Gear;
import com.chemiera.chera.machine.ProcessNode;
import com.machinera.mhera.content.ChemicalReactionRecipes;
import com.machinera.mhera.content.ProcessingMachine;
import com.machinera.mhera.logistics.CellPlatform;
import com.machinera.mhera.power.FeItems;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import org.slf4j.LoggerFactory;

/**
 * Loads actual controller inventories and stacks twice; optional handoff is between identical MC
 * versions.
 */
final class LegacyChecks {
    private static final String ACID = "chera:legacy_sulfuric_acid";
    private static final String LFP = "chera:legacy_lithium_iron_phosphate_battery";
    private static final String GYPSUM = "chera:legacy_gypsum_dust";

    private LegacyChecks() {}

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("Legacy stock: " + message);
    }

    private static void craft(ServerLevel level, String output, String... ids) {
        ItemStack[] items =
                Arrays.stream(ids).map(s -> Chemiera.stack(s, 1)).toArray(ItemStack[]::new);
        for (var stack : items) require(!stack.isEmpty(), "Missing ingredient of " + output);
        var result = Recipes.grid(level, items);
        require(
                Chemiera.itemId(result).equals(LegacyMaterials.canonical(output))
                        && result.getCount() == 1,
                "Expected " + output + ", got " + result);
    }

    private static void assembly(ServerLevel level) {
        String p = "mhera:lead_plate", b = "mhera:advanced_re_battery";
        craft(
                level,
                "mhera:lead_acid_battery",
                p,
                "mhera:double_insulated_gold_cable",
                p,
                b,
                "chera:battery_separator",
                b,
                p,
                "mhera:rubber",
                p);
        p = "mhera:gold_plate";
        String c = "mhera:carbon_plate", n = "chera:nmc_cathode";
        craft(
                level,
                "mhera:ternary_lithium_battery",
                c,
                "mhera:advanced_circuit",
                c,
                n,
                LFP,
                n,
                p,
                "mhera:iridium_shard",
                p);
        String i = "chera:insulator";
        craft(
                level,
                "chera:drive_battery",
                i,
                "chera:conductive_paste",
                i,
                LFP,
                "mhera:advanced_circuit",
                LFP,
                i,
                "chera:composite_plate",
                i);
    }

    private static void checkOreInputs() {
        for (String metal : new String[] {"nickel", "zinc"}) {
            var holder = Chemiera.item(metal + "_ingot").builtInRegistryHolder();
            require(
                    holder.tags()
                            .anyMatch(
                                    t ->
                                            t.location().getPath().equals("ingots/" + metal)
                                                    && (t.location().getNamespace().equals("c")
                                                            || t.location()
                                                                    .getNamespace()
                                                                    .equals("forge"))),
                    "Missing common ingot tag " + metal);
        }
        for (String ore : new String[] {"spodumene", "sphalerite", "nickel_copper_sulfide"}) {
            var holder = Chemiera.item(ore).builtInRegistryHolder();
            require(
                    holder.tags()
                            .noneMatch(
                                    t ->
                                            t.location()
                                                    .getPath()
                                                    .matches(
                                                            "(ores|dusts|raw_materials)/(nickel|zinc|copper|lithium)")),
                    "Generic metal tag " + ore);
            require(
                    ProcessingMachine.recipe("macerator", "chera:" + ore) == null,
                    "Generic crusher accepted " + ore);
            String product = "chera:" + ore.replace("_sulfide", "") + "_concentrate";
            var sources =
                    Catalog.processes().stream()
                            .filter(
                                    r ->
                                            r.itemsOut().stream()
                                                    .anyMatch(out -> out.id().equals(product)))
                            .toList();
            require(
                    sources.size() == 1
                            && sources.get(0).machine().equals("slow_mill")
                            && sources.get(0).itemsIn().size() == 1
                            && sources.get(0).itemsIn().get(0).id().equals("chera:" + ore),
                    "Unexpected concentrate source " + product);
        }
    }

    private static void checkProfile() {
        checkOreInputs();
        for (var pair : LegacyMaterials.materials().entrySet()) {
            String primary = "mhera:" + pair.getKey();
            String stored = "chera:" + pair.getValue().id();
            boolean fluid = pair.getValue().kind().equals("fluid");
            boolean exists =
                    fluid
                            ? Chemiera.fluid(primary) != Fluids.EMPTY
                            : Chemiera.item(primary) != Items.AIR;
            String selected = exists ? primary : stored;
            require(
                    selected.equals(LegacyMaterials.canonical(primary))
                            && selected.equals(LegacyMaterials.canonical(stored)),
                    "Wrong host product " + primary);
            if (fluid) {
                require(Chemiera.fluid(stored) != Fluids.EMPTY, "Unknown " + stored);
                require(
                        Chemiera.item(stored + "_bucket") != Items.AIR
                                && Chemiera.item(stored + "_cell") != Items.AIR,
                        "Missing containers for " + stored);
            }
        }
        for (String id :
                new String[] {
                    "sulfur_combustion_air",
                    "sulfur_dioxide_oxidation_air",
                    "sulfur_trioxide_hydration",
                    "hydrochloric_acid",
                    "sodium_silicate",
                    "precipitated_silica",
                    "reinforced_rubber",
                    "plant_hydrolysis",
                    "hydrolysate_ethanol"
                }) {
            var recipe = ChemicalReactionRecipes.byId("mhera:chemical_reaction/" + id);
            require(recipe != null, "Missing production route " + id);
            for (var out : recipe.fluidOutputs())
                require(
                        Chemiera.fluid(out.fluidId()) != Fluids.EMPTY
                                && LegacyMaterials.canonical(out.fluidId()).equals(out.fluidId()),
                        "Unusable fluid from " + id);
            for (var out : recipe.itemOutputs())
                require(
                        Chemiera.item(out.itemId()) != Items.AIR
                                && LegacyMaterials.canonical(out.itemId()).equals(out.itemId()),
                        "Unusable item from " + id);
        }
    }

    private static void loadInventory(TablePorts probes) {
        var node = probes.node();
        require(probes.fluid(Direction.UP, ACID, 733, true) == 733, "Tank rejected old acid");
        node.setItem(0, Chemiera.stack(GYPSUM, 7));
        ItemStack partial =
                CellPlatform.withContents(Chemiera.stack("mhera:fluid_cell", 1), ACID, 381);
        node.setItem(1, partial);
        node.setItem(2, Chemiera.stack("legacy_hydrochloric_acid_bucket", 1));
        node.setItem(3, Chemiera.stack("legacy_ethanol_cell", 3));
        var battery = Chemiera.stack(LFP, 1);
        require(FeItems.charge(battery, 8_192) == 8_192, "Cannot charge retained battery");
        node.setItem(6, battery);
        for (int slot : new int[] {0, 1, 2, 3, 6})
            Gear.putText(node.getItem(slot), "qa_mark", "retained");
        require(node.receive(4_009) == 4_009, "FE rejected");
    }

    private static void verify(ProcessNode node) {
        require(
                node.inputId(0).equals(LegacyMaterials.canonical(ACID))
                        && node.inputAmount(0) == 733,
                "Incorrect saved acid");
        require(node.feStored() == 4_009, "Controller FE changed");
        require(
                node.itemId(0).equals(LegacyMaterials.canonical(GYPSUM))
                        && node.getItem(0).getCount() == 7,
                "Gypsum count changed");
        require(
                node.getItem(3).getCount() == 3 && node.getItem(2).getCount() == 1,
                "A container count changed");
        for (int slot : new int[] {0, 1, 2, 3, 6}) {
            var input = node.getItem(slot);
            var converted = LegacyStock.convert(input);
            require(LegacyStock.convert(converted) == converted, "Conversion repeated");
            require(
                    Gear.text(converted, "qa_mark").equals("retained"),
                    "Lost metadata slot " + slot);
            require(input.getCount() == converted.getCount(), "Count mismatch " + slot);
            if (slot == 1 || slot == 3) {
                var contents = CellPlatform.contents(converted);
                String fluid = slot == 1 ? ACID : "chera:legacy_ethanol";
                require(
                        contents.id().equals(LegacyMaterials.canonical(fluid))
                                && contents.amount() == (slot == 1 ? 381 : 1000),
                        "Bad cell " + contents);
            } else if (slot == 2) {
                require(
                        Chemiera.itemId(converted)
                                .equals(
                                        LegacyMaterials.canonical("chera:legacy_hydrochloric_acid")
                                                + "_bucket"),
                        "Retyped bucket");
            } else {
                require(
                        Chemiera.itemId(converted)
                                .equals(LegacyMaterials.canonical(slot == 6 ? LFP : GYPSUM)),
                        "Wrong stored material slot " + slot);
            }
            if (slot == 6) {
                require(
                        FeItems.stored(converted) == 8192
                                && FeItems.capacity(converted) == 80_000_000,
                        "Battery charge changed");
                var trial = converted.copy();
                require(
                        FeItems.discharge(trial, 512) == 512 && FeItems.stored(trial) == 7680,
                        "Retained LFP cannot power a machine");
            }
            node.setItem(slot, converted);
        }
    }

    static void run(ServerLevel level, BlockPos pad) {
        checkProfile();
        assembly(level);
        boolean retained = ACID.equals(LegacyMaterials.canonical(ACID));
        String handoff = System.getProperty("chera.qa.stockFile", "");
        level.setBlock(pad, Chemiera.block("catalytic_pool").defaultBlockState(), 3);
        try {
            var probes = new TablePorts(level, (ProcessNode) level.getBlockEntity(pad));
            loadInventory(probes);
            CompoundTag tag = probes.save();
            if (!handoff.isEmpty()) {
                var file = Path.of(handoff);
                if (retained) {
                    Files.createDirectories(file.getParent());
                    try (var out = new DataOutputStream(Files.newOutputStream(file))) {
                        NbtIo.write(tag, out);
                    }
                } else {
                    require(
                            Files.isRegularFile(file) && Files.size(file) < 65536,
                            "Missing QA stock fixture " + file);
                    try (var in = new DataInputStream(Files.newInputStream(file))) {
                        tag = NbtIo.read(in);
                    }
                    tag.putInt("x", pad.getX());
                    tag.putInt("y", pad.getY());
                    tag.putInt("z", pad.getZ());
                }
            } else {
                tag.putString("Fluid0", ACID);
            }
            for (int pass = 0; pass < 2; pass++) {
                var restored = probes.restore(tag);
                require(restored != null, "Stock restore failed");
                level.removeBlockEntity(pad);
                level.setBlockEntity(restored);
                verify(restored);
                probes = new TablePorts(level, restored);
                tag = probes.save();
            }
            LoggerFactory.getLogger("ChemieraQA")
                    .info(
                            "CHERA-QA PASS legacy_stock host={} handoff={} acid=733 cell=381 gypsum=7 LFP=8192 FE reloads=2",
                            ChemicalReactionRecipes.builtin().size(),
                            handoff.isEmpty() ? "local" : retained ? "write" : "read");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            if (level.getBlockEntity(pad) instanceof ProcessNode node) node.clearContent();
            level.removeBlock(pad, false);
        }
    }
}
