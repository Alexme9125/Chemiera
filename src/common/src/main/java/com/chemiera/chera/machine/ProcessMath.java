package com.chemiera.chera.machine;

import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** Deterministic operating point and preview for one batch. No result is rolled by the GUI. */
public final class ProcessMath {
    private ProcessMath() {}

    /** Batches at normal activity before an advanced catalyst has to be regenerated. */
    public static final int CATALYST_LIFE = 128;

    /** Inputs to the preview use zero to request the suggested operating point. */
    public record Settings(int heat, int pressure) {
        public Settings {
            if (heat < 0 || heat > 3 || pressure < 0 || pressure > 3) {
                throw new IllegalArgumentException("Control outside range");
            }
        }
    }

    /** Energy, duration and output limits used both by the reservation and by the client. */
    public record Forecast(int ticks, int fe, List<Part> items, List<Part> fluids) {
        /** Whole FE drawn during an uninterrupted batch. */
        public long total() {
            return (long) ticks * fe;
        }
    }

    /**
     * A machine extension changes only the work rate. Every finished batch still pays its full
     * cost.
     */
    public static Forecast forecast(Process recipe, Settings settings, int activity) {
        int heat = delta(settings.heat(), recipe.heat());
        int pressure = delta(settings.pressure(), recipe.pressure());
        int rate = Math.max(45, 100 + heat * 18 + pressure * 8);
        int power = Math.max(45, 100 + heat * 27 + pressure * 16);
        int wear = Math.max(0, Math.min(CATALYST_LIFE, activity));
        // Reduced catalytic activity affects kinetics, never equilibrium.
        var rule = com.chemiera.chera.api.CatalystRule.find(recipe.catalyst());
        int floor = rule == null ? 75 : rule.minimumEfficiency();
        int efficiency =
                wear < CATALYST_LIFE / 2 ? floor + wear * (100 - floor) * 2 / CATALYST_LIFE : 100;
        int ticks = Math.max(1, (int) Math.ceil(recipe.ticks() * 10000.0 / (rate * efficiency)));
        int fe = (int) Math.ceil(recipe.fe() * power / 100.0);
        List<Part> items = recipe.itemsOut();
        List<Part> fluids = recipe.fluidsOut();
        if (heat != 0 || pressure != 0) {
            // Trace products respond to selectivity. A tuning change cannot multiply ore recovery.
            int odds = Math.max(50, 100 + pressure * 8 - Math.abs(heat) * 12);
            items = items.stream().map(part -> adjusted(part, odds)).toList();
            if (recipe.id().equals("ammonia_synthesis")) {
                fluids = ammonia(recipe, heat, pressure);
            }
        }
        return new Forecast(ticks, fe, items, fluids);
    }

    private static int adjustChance(int chance, int scale) {
        if (chance == 0 || chance == 10000) return chance;
        return Math.max(1, Math.min(10000, chance * scale / 100));
    }

    private static Part adjusted(Part part, int scale) {
        if (!part.variable()) return part;
        return new Part(
                part.id(),
                part.amount(),
                adjustChance(part.chance(), scale),
                part.bonus(),
                adjustChance(part.bonusChance(), scale));
    }

    /**
     * Resolve variable item outputs once at commit. Only a stochastic lane draws a number.
     * Returning ordinary fixed stacks avoids a second bonus when placing them into the inventory.
     */
    public static List<Part> resolveItems(Forecast forecast, RandomGenerator random) {
        var rolled = new ArrayList<Part>(forecast.items().size());
        for (var part : forecast.items()) {
            int count = part.guaranteedAmount();
            if (part.variable()) {
                int odds = part.bonus() == 0 ? part.chance() : part.bonusChance();
                if (random.nextInt(10000) < odds) count = part.maximumAmount();
            }
            if (count != 0) rolled.add(new Part(part.id(), count, 10000));
        }
        return List.copyOf(rolled);
    }

    private static int delta(int choice, int base) {
        return choice == 0 || base == 0 ? 0 : choice - base;
    }

    private static List<Part> ammonia(Process recipe, int heat, int pressure) {
        // Applying the same extent to both gases preserves N2 + 3 H2 <=> 2 NH3.
        int nitrogen = amount(recipe.fluidsIn(), "chera:nitrogen");
        int hydrogen = amount(recipe.fluidsIn(), "mhera:hydrogen");
        int max = Math.min(nitrogen, hydrogen / 3);
        int baseline = amount(recipe.fluidsOut(), "chera:ammonia") / 2;
        if (max < 2 || baseline <= 0 || recipe.fluidsOut().size() != 3) return recipe.fluidsOut();
        int extent =
                Math.max(1, Math.min(max - 1, baseline + max * (pressure * 7 - heat * 5) / 100));
        var results = new ArrayList<Part>();
        for (Part p : recipe.fluidsOut()) {
            int n =
                    switch (p.id()) {
                        case "chera:nitrogen" -> nitrogen - extent;
                        case "mhera:hydrogen" -> hydrogen - 3 * extent;
                        case "chera:ammonia" -> extent * 2;
                        default -> 0;
                    };
            if (n <= 0 || n > MachineLayout.CAPACITY) return recipe.fluidsOut();
            results.add(new Part(p.id(), n, p.chance()));
        }
        return List.copyOf(results);
    }

    private static int amount(List<Part> values, String id) {
        return values.stream().filter(p -> p.id().equals(id)).mapToInt(Part::amount).sum();
    }
}
