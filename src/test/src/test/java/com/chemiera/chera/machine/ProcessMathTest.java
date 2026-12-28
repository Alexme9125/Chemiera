package com.chemiera.chera.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.machine.ProcessMath.Settings;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

final class ProcessMathTest {
    private static final Settings AUTOMATIC = new Settings(0, 0);

    @Test
    void automaticSettingsMatchTheCatalogEvenWithOptionalIntegration() {
        for (var recipe : Catalog.processes()) {
            var plan = ProcessMath.forecast(recipe, AUTOMATIC, ProcessMath.CATALYST_LIFE);
            assertEquals(recipe.ticks(), plan.ticks(), recipe.id());
            assertEquals(recipe.fe(), plan.fe(), recipe.id());
            assertEquals((long) recipe.ticks() * recipe.fe(), plan.total(), recipe.id());
            assertEquals(recipe.itemsOut(), plan.items(), recipe.id());
            assertEquals(recipe.fluidsOut(), plan.fluids(), recipe.id());
            var layout = MachineLayout.of(recipe.machine());
            assertTrue(
                    layout.pool()
                            || (recipe.catalyst().isEmpty()
                                    && recipe.heat() == 0
                                    && recipe.pressure() == 0),
                    recipe.id());
            assertLanes(recipe.itemsIn(), layout.inputItems(), 64, recipe.id());
            assertLanes(recipe.itemsOut(), layout.outputItems(), 64, recipe.id());
            assertLanes(
                    recipe.fluidsIn(), layout.inputFluids(), MachineLayout.CAPACITY, recipe.id());
            assertLanes(
                    recipe.fluidsOut(), layout.outputFluids(), MachineLayout.CAPACITY, recipe.id());
        }
    }

    private static void assertLanes(List<Part> parts, int count, int limit, String id) {
        assertTrue(parts.size() <= count, id);
        assertEquals(parts.size(), parts.stream().map(Part::id).distinct().count(), id);
        for (var part : parts) assertTrue(part.maximumAmount() <= limit, id);
    }

    @Test
    void tankAndTrayUpgradesWorkIndependently() {
        var pool = MachineLayout.of("catalytic_pool");
        assertEquals(4, pool.inputItems(false));
        assertEquals(4, pool.outputItems(false));
        assertEquals(2, pool.inputFluids(false));
        assertEquals(2, pool.outputFluids(false));
        assertEquals(6, pool.inputItems(true));
        assertEquals(6, pool.outputItems(true));
        assertEquals(3, pool.inputFluids(true));
        assertEquals(3, pool.outputFluids(true));
        assertTrue(
                Catalog.process("ammonia_synthesis").fluidsOut().size() > pool.outputFluids(false));
        assertTrue(
                Catalog.process("granulated_fertilizer").itemsIn().size() > pool.inputItems(false));
        var electrolyzer = MachineLayout.of("molten_electrolyzer");
        assertEquals(4, electrolyzer.outputFluids(false));
        assertEquals(4, electrolyzer.outputItems(false));
    }

    @Test
    void ammoniaKeepsNitrogenAndHydrogenBalancedAtEveryOperatingPoint() {
        var p = Catalog.process("ammonia_synthesis");
        int n2 = amount(p.fluidsIn(), "chera:nitrogen");
        int h2 = amount(p.fluidsIn(), "mhera:hydrogen");
        for (int t = 0; t <= 3; t++)
            for (int pressure = 0; pressure <= 3; pressure++) {
                var plan =
                        ProcessMath.forecast(
                                p, new Settings(t, pressure), ProcessMath.CATALYST_LIFE);
                int nh3 = amount(plan.fluids(), "chera:ammonia");
                assertEquals(n2 * 2, 2 * amount(plan.fluids(), "chera:nitrogen") + nh3);
                assertEquals(h2 * 2, 2 * amount(plan.fluids(), "mhera:hydrogen") + 3 * nh3);
                assertTrue(plan.ticks() > 0 && plan.fe() > 0);
            }
        var hot = ProcessMath.forecast(p, new Settings(3, 3), ProcessMath.CATALYST_LIFE);
        var low = ProcessMath.forecast(p, new Settings(2, 1), ProcessMath.CATALYST_LIFE);
        assertTrue(hot.ticks() < p.ticks() && hot.fe() > p.fe());
        assertTrue(amount(hot.fluids(), "chera:ammonia") < amount(p.fluidsOut(), "chera:ammonia"));
        assertTrue(amount(low.fluids(), "chera:ammonia") < amount(p.fluidsOut(), "chera:ammonia"));
    }

    private static int amount(List<Part> parts, String id) {
        return parts.stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow().amount();
    }

    @Test
    void catalystLossChangesKineticsButCannotMultiplyMetalRecovery() {
        var recipe = Catalog.process("copper_tail_recovery");
        var spent = ProcessMath.forecast(recipe, AUTOMATIC, 1);
        assertTrue(spent.ticks() > recipe.ticks());
        assertEquals(recipe.itemsOut(), spent.items());
        for (int t = 1; t <= 3; t++)
            for (int pressure = 1; pressure <= 3; pressure++) {
                var limited = ProcessMath.forecast(recipe, new Settings(t, pressure), 1);
                assertEquals(1, amount(limited.items(), "minecraft:copper_ingot"));
            }
        assertThrows(IllegalArgumentException.class, () -> new Settings(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Settings(3, 4));
    }

    private static final class Draw extends Random {
        private final int roll;
        private int calls;

        Draw(int roll) {
            this.roll = roll;
        }

        @Override
        public int nextInt(int bound) {
            assertEquals(10000, bound);
            assertEquals(0, calls++, "a branch may roll only once");
            return roll;
        }
    }

    @Test
    void fixedAndAdditionalOutputsShareOneReservation() {
        for (String name : List.of("cobalt_precipitation", "pgm_recovery", "gallium_separation")) {
            var p = Catalog.process(name);
            var part = p.itemsOut().get(0);
            boolean optional = name.equals("gallium_separation");
            int base = optional ? 0 : 1;
            int rate = name.equals("pgm_recovery") ? 625 : 1250;
            assertEquals(base, part.guaranteedAmount());
            assertEquals(base + 1, part.maximumAmount());
            assertEquals(optional ? rate : 10000, part.chance());
            assertEquals(optional ? 0 : rate, part.bonusChance());
            var forecast = ProcessMath.forecast(p, AUTOMATIC, 128);
            int extras = 0;
            for (int i = 0; i < 10000; i++) {
                var draw = new Draw(i);
                var resolved = ProcessMath.resolveItems(forecast, draw);
                int count = resolved.isEmpty() ? 0 : amount(resolved, part.id());
                assertEquals(1, draw.calls);
                assertEquals(base + (i < rate ? 1 : 0), count);
                extras += count - base;
                for (var result : resolved) {
                    assertFalse(result.variable());
                    assertEquals(result.amount(), result.maximumAmount());
                }
                if (name.equals("pgm_recovery"))
                    assertEquals(1, amount(resolved, "chera:spent_tailings"));
            }
            assertEquals(rate, extras);
        }
    }

    @Test
    void recoverySettingsNeverScaleTheGuaranteedAmountOrExchangeRate() {
        for (String name : List.of("cobalt_precipitation", "pgm_recovery")) {
            var p = Catalog.process(name);
            int rate = name.equals("pgm_recovery") ? 625 : 1250;
            for (int heat = 0; heat <= 3; heat++) {
                for (int pressure = 0; pressure <= 3; pressure++) {
                    var settings = new Settings(heat, pressure);
                    var preview = ProcessMath.forecast(p, settings, 128);
                    var part = preview.items().get(0);
                    int multiplier =
                            100
                                    + (pressure == 0 ? 0 : pressure - 2) * 8
                                    - (heat == 0 ? 0 : Math.abs(heat - 2)) * 12;
                    assertEquals(rate * multiplier / 100, part.bonusChance());
                    assertEquals(1, part.guaranteedAmount());
                    assertEquals(2, part.maximumAmount());
                    assertEquals(
                            1,
                            amount(ProcessMath.resolveItems(preview, new Draw(9999)), part.id()));
                    assertEquals(
                            2, amount(ProcessMath.resolveItems(preview, new Draw(0)), part.id()));
                    assertEquals(preview, ProcessMath.forecast(p, settings, 128));
                    var seed = new Random(73519);
                    var saved = ProcessMath.resolveItems(preview, seed);
                    assertEquals(saved, ProcessMath.resolveItems(preview, new Random(73519)));
                }
            }
        }
        for (String name :
                List.of(
                        "cobalt_calcination",
                        "iridium_concentration",
                        "iridium_refining",
                        "mixed_copper_recovery",
                        "nickel_reduction",
                        "zinc_electrolysis")) {
            var p = Catalog.process(name);
            var preview = ProcessMath.forecast(p, new Settings(3, 3), 1);
            var draw = new Draw(0);
            assertEquals(p.itemsOut(), ProcessMath.resolveItems(preview, draw));
            assertEquals(0, draw.calls);
        }
    }

    @Test
    void aBadProbabilityCannotCreateAnUnreservedStack() {
        String id = "chera:cobalt_precipitate";
        assertThrows(IllegalArgumentException.class, () -> new Part(id, 1, 50, 1, 100));
        assertThrows(IllegalArgumentException.class, () -> new Part(id, 64, 10000, 1, 100));
        assertThrows(IllegalArgumentException.class, () -> new Part(id, 1, 10000, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Part(id, 1, 10000, 0, 100));
        assertThrows(IllegalArgumentException.class, () -> new Part(id, 1, 10000, 1, 10001));
        assertEquals("+1 (12.5%)", new Part(id, 1, 10000, 1, 1250).oddsLabel());
        assertEquals("12.5%", new Part(id, 1, 1250).oddsLabel());
    }
}
