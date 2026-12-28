package com.chemiera.qa;

import com.chemiera.chera.Chemiera;
import com.chemiera.chera.api.CatalystRule;
import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.data.Catalog;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

/** Exercises the shipped tag choices and catalyst cycle on real block entities. */
final class CatalystRuleChecks {
    private CatalystRuleChecks() {}

    private static void require(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("Catalyst and tag extension - " + message);
    }

    private static void changedRule(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        String name = "wear_probe", active = "minecraft:gold_nugget";
        String id = name + ":batch";
        try {
            Gameplay.configure(
                    name,
                    (rules, recipes) -> {
                        rules.set(
                                "catalysts",
                                active,
                                Map.of("life", 4, "spent", "minecraft:raw_gold"));
                        recipes.add(
                                new Catalog.Process(
                                        "batch",
                                        "catalytic_pool",
                                        java.util.List.of(
                                                new Catalog.Part("minecraft:stone", 1, 10000)),
                                        java.util.List.of(),
                                        java.util.List.of(
                                                new Catalog.Part("minecraft:gravel", 1, 10000)),
                                        java.util.List.of(),
                                        active,
                                        10,
                                        8,
                                        0,
                                        0,
                                        "mineral",
                                        "",
                                        "",
                                        false));
                    });
            var table = MachineChecks.place(level, pos, "catalytic_pool");
            var machine = table.node();
            machine.setItem(0, Chemiera.stack("minecraft:stone", 1));
            machine.setItem(12, Chemiera.stack(active, 1));
            machine.receive(200);
            require(machine.selectProcess(id), "probe select");
            MachineChecks.advance(table, 2);
            var saved = table.save();
            require(
                    table.number("Progress") == 2 && table.number("CatalystKey") != 0,
                    "missing wear stamp");
            Gameplay.configure(
                    name,
                    r ->
                            r.set(
                                    "catalysts",
                                    active,
                                    Map.of("life", 1, "spent", "minecraft:raw_gold")));
            MachineChecks.advance(table, 12);
            var copy = table.restore(saved);
            for (var held : java.util.List.of(machine, copy)) {
                require(
                        held.selectedProcessId().equals(id)
                                && held.itemId(0).equals("minecraft:stone")
                                && held.itemId(12).equals(active)
                                && held.getItem(6).isEmpty()
                                && held.feStored() == 184
                                && !held.canPlaceItem(0, Chemiera.stack("minecraft:stone", 1)),
                        "old work applied new wear");
            }
        } finally {
            Gameplay.configure(name, (r, p) -> {});
            if (level.getBlockEntity(pos) instanceof com.chemiera.chera.machine.ProcessNode node)
                node.clearContent();
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    static void run(GameTestHelper test) {
        var rules = Gameplay.current();
        String active = "minecraft:iron_nugget", spent = "chera:iron_oxide";
        var rule = CatalystRule.find(active);
        require(
                rule != null && rule.batches() == 2 && rule.regenerationProcess() != null,
                "missing recovery link");
        var recipes =
                ChemieraApi.forMachine("catalytic_pool").stream()
                        .filter(p -> p.id().startsWith("fieldwork:tumble_stone"))
                        .toList();
        require(
                recipes.size() == 2
                        && recipes.stream()
                                .allMatch(p -> p.fluidsIn().get(0).id().equals("minecraft:water")),
                "tag expansion");
        var recipe =
                recipes.stream()
                        .filter(p -> p.itemsIn().get(0).id().equals("minecraft:stone"))
                        .findFirst()
                        .orElseThrow();
        var catalog = Catalog.processes();
        try {
            Gameplay.configure(
                    "chera_qa",
                    r ->
                            r.set(
                                    "catalysts",
                                    "minecraft:bone",
                                    Map.of("spent", "chera_qa:unregistered")));
            throw new IllegalStateException("Missing spent item accepted");
        } catch (IllegalArgumentException expected) {
            require(
                    Gameplay.current() == rules && catalog == Catalog.processes(),
                    "partial rule update");
        }
        var level = test.getLevel();
        var at = test.absolutePos(new BlockPos(4, 3, 5));
        changedRule(test, at);
        var table = MachineChecks.place(level, at, "catalytic_pool");
        try {
            var machine = table.node();
            require(machine.selectProcess(recipe.id()), "selection");
            machine.setItem(0, Chemiera.stack("minecraft:stone", 2));
            require(table.fluid(Direction.UP, "minecraft:water", 200, true) == 200, "tag water");
            require(table.catalyst(Direction.UP, active, true), "catalyst load");
            machine.receive(2000);
            MachineChecks.advance(table, 40);
            require(
                    machine.getItem(6).getCount() == 1
                            && active.equals(machine.itemId(12))
                            && machine.feStored() == 1360,
                    "first batch");
            var copy = table.restore(table.save());
            require(
                    copy.getItem(12).getCount() == 1 && active.equals(copy.itemId(12)),
                    "catalyst save");
            machine.setItem(12, copy.getItem(12).copy());
            MachineChecks.advance(table, 40);
            require(
                    machine.getItem(6).getCount() == 2
                            && spent.equals(machine.itemId(12))
                            && machine.feStored() == 720,
                    "spent item");
            require(
                    machine.canTakeItemThroughFace(12, machine.getItem(12), Direction.DOWN),
                    "spent extraction");
            var used = machine.removeItem(12, 1);
            machine.clearContent();
            var kiln = MachineChecks.place(level, at, "pyrolyzer");
            var regen = kiln.node();
            require(regen.selectProcess(rule.regeneration()), "regen selection");
            regen.setItem(0, used);
            require(kiln.fluid(Direction.UP, "mhera:hydrogen", 150, true) == 150, "regen hydrogen");
            regen.receive(2000);
            MachineChecks.advance(kiln, 60);
            require(
                    active.equals(regen.itemId(6))
                            && regen.getItem(6).getCount() == 1
                            && regen.getItem(0).isEmpty()
                            && regen.inputAmount(0) == 0
                            && regen.feStored() == 80,
                    "regeneration");
        } finally {
            if (level.getBlockEntity(at) instanceof com.chemiera.chera.machine.ProcessNode machine)
                machine.clearContent();
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
    }
}
