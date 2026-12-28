package com.chemiera.chera.api;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.machine.MachineLayout;
import com.chemiera.chera.machine.ProcessMath;
import com.chemiera.chera.sync.ProcessWire;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class GameplayTest {
    private static final String MACHINE = "lab:separators/membrane_filter_with_sampling_ports";
    private static final String CATALYST = "lab:porous_carrier";

    @AfterEach
    void reset() {
        Catalog.clearRemote();
        ChemieraApi.clearDatapack();
        Gameplay.configure("lab", (rules, recipes) -> {});
        Gameplay.configure("other", (rules, recipes) -> {});
    }

    private Process sample() {
        return new Process(
                "salt",
                MACHINE,
                List.of(new Part("minecraft:clay_ball", 1, 10000)),
                List.of(),
                List.of(new Part("minecraft:gravel", 1, 10000)),
                List.of(),
                CATALYST,
                120,
                32,
                1,
                2,
                "mineral",
                "",
                "",
                false);
    }

    private void install() {
        Gameplay.configure(
                "lab",
                (rules, recipes) -> {
                    rules.set(
                            "machines",
                            MACHINE,
                            Map.of(
                                    "input_items",
                                    2,
                                    "output_items",
                                    2,
                                    "controls",
                                    true,
                                    "catalyst",
                                    true,
                                    "name",
                                    "复合膜过滤机"));
                    rules.set(
                            "catalysts",
                            CATALYST,
                            Map.of(
                                    "life",
                                    10,
                                    "wear",
                                    2,
                                    "extra_wear",
                                    1,
                                    "minimum_efficiency",
                                    60,
                                    "spent",
                                    "lab:spent"));
                    rules.set("recovery", "steam", Map.of("fluid", "mhera:steam", "percent", 20));
                    rules.set("vehicles", "chera:bulldozer", Map.of("interval", 11));
                    recipes.add(sample());
                });
    }

    @Test
    void longProfileAndRuleSnapshotTravelTogether() {
        install();
        var original = Gameplay.current();
        var rows = Catalog.processes();
        var frames = ProcessWire.frames(1, rows);
        Gameplay.configure("lab", (rules, recipes) -> {});
        assertNull(Catalog.process("lab:salt"));
        assertThrows(IllegalArgumentException.class, () -> MachineLayout.of(MACHINE));
        var receiver = new ProcessWire.Receiver();
        for (int i = 0; i < frames.size(); i++) {
            var result = receiver.accept(frames.get(i));
            if (i + 1 < frames.size()) assertNull(result);
            else {
                assertEquals(rows, result);
                assertEquals(original.definitions(), receiver.rules().definitions());
                ChemieraApi.remote(result, receiver.rules());
            }
        }
        assertEquals(2, MachineLayout.of(MACHINE).inputItems());
        assertEquals(11, Gameplay.current().vehicles().get("chera:bulldozer").interval());
        assertEquals(20, Gameplay.current().recovery().get("lab:steam").percent());
        assertEquals(10, CatalystRule.find(CATALYST).life());
        assertNotNull(Catalog.process("lab:salt"));
        Catalog.clearRemote();
        assertTrue(Gameplay.current().definitions().isEmpty());
    }

    @Test
    void invalidCrossReferencesCannotReplaceValidRules() {
        install();
        var previous = Gameplay.current();
        var before = Catalog.processes();
        assertThrows(IllegalArgumentException.class, () -> Gameplay.configure("lab", rules -> {}));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Gameplay.configure(
                                "other",
                                r -> r.set("vehicles", "chera:bulldozer", Map.of("interval", 10))));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Gameplay.configure(
                                "other",
                                r ->
                                        r.set(
                                                "machines",
                                                "broken",
                                                Map.of("input_items", 7, "output_items", 1))));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Gameplay.configure(
                                "other",
                                r ->
                                        r.set(
                                                "catalysts",
                                                "bad",
                                                Map.of("life", 0, "spent", "lab:used"))));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Gameplay.configure(
                                "other",
                                r -> r.set("catalysts", "bad", Map.of("spent", "lab:spent"))));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Gameplay.configure(
                                "other",
                                r ->
                                        r.set(
                                                "vehicles",
                                                "chera:road_roller",
                                                Map.of("speed", "NaN"))));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Gameplay.configure(
                                "other",
                                r ->
                                        r.set(
                                                "recovery",
                                                "test",
                                                Map.of("fluid", "minecraft:water", "prcent", 90))));
        assertSame(before, Catalog.processes());
        assertSame(previous, Gameplay.current());
    }

    @Test
    void ruleOnlyUpdatesRefreshMachinesAndNotifyOnce() {
        var calls = new AtomicInteger();
        ChemieraApi.applyDatapack(
                List.of(),
                Set.of(),
                p -> {},
                true,
                calls::incrementAndGet,
                Map.of("vehicles/chera:bulldozer", Map.of("interval", "19")),
                s -> {});
        var before = Catalog.processes();
        Gameplay.configure(
                "lab", r -> r.set("vehicles", "chera:bulldozer", Map.of("interval", 22)));
        assertEquals(19, Gameplay.current().vehicles().get("chera:bulldozer").interval());
        assertSame(before, Catalog.processes());
        Gameplay.configure("other", r -> r.disable("catalysts", "chera:advanced_polymer_catalyst"));
        assertNotSame(before, Catalog.processes());
        assertEquals(1, calls.get());
        assertNull(CatalystRule.find("chera:advanced_polymer_catalyst"));
        ChemieraApi.clearDatapack();
        assertEquals(22, Gameplay.current().vehicles().get("chera:bulldozer").interval());
    }

    @Test
    void catalystActivityWearAndDeactivation() {
        assertEquals(0, CatalystRule.key("chera:advanced_metal_catalyst"));
        assertEquals(128, CatalystRule.find("chera:advanced_metal_catalyst").batches());
        assertNull(CatalystRule.find("chera:iron_catalyst"));
        install();
        var rule = CatalystRule.find(CATALYST);
        assertTrue(CatalystRule.isSpent("lab:spent"));
        assertFalse(CatalystRule.isSpent("chera:spent_tailings"));
        assertNotEquals(0, CatalystRule.key(CATALYST));
        assertEquals(5, rule.batches());
        var recipe = Catalog.process("lab:salt");
        var auto = new ProcessMath.Settings(0, 0);
        assertEquals(2, rule.afterBatch(0, recipe, auto));
        assertEquals(5, rule.afterBatch(0, recipe, new ProcessMath.Settings(3, 3)));
        assertEquals(10, rule.afterBatch(Integer.MAX_VALUE, recipe, auto));
        assertEquals(128, rule.activity(0));
        assertEquals(0, rule.activity(10));
        assertEquals(120, ProcessMath.forecast(recipe, auto, rule.activity(0)).ticks());
        assertEquals(200, ProcessMath.forecast(recipe, auto, 0).ticks());
    }
}
