package com.chemiera.chera.api;

import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.machine.ProcessMath;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Wear is stored on one active catalyst, not on a machine. Regeneration uses ordinary processes.
 */
public record CatalystRule(
        String id,
        String spent,
        int life,
        int wear,
        int extraWear,
        int minimumEfficiency,
        String regeneration) {
    private static final Map<String, Map<String, String>> BASE = builtins();

    private static Map<String, Map<String, String>> builtins() {
        Map<String, Map<String, String>> rules = new LinkedHashMap<>();
        for (String material : new String[] {"zeolite", "metal", "polymer", "platinum"}) {
            String item = "advanced_" + material + "_catalyst";
            rules.put(
                    "chera:" + item,
                    Map.of(
                            "spent",
                            "chera:spent_" + item,
                            "life",
                            material.equals("platinum")
                                    ? "512"
                                    : Integer.toString(ProcessMath.CATALYST_LIFE),
                            "regeneration",
                            "chera:" + material + "_regeneration"));
        }
        return Map.copyOf(rules);
    }

    /** Original catalyst items, their service lives and recovery recipes. */
    public static Map<String, Map<String, String>> defaults() {
        return BASE;
    }

    static CatalystRule parse(String id, RuleFields fields) {
        var base = BASE.getOrDefault(id, Map.of());
        String spent = fields.material("spent", base.get("spent"));
        if (id.equals(spent))
            throw new IllegalArgumentException("Catalyst and spent item must differ");
        int life = fields.integer("life", ProcessMath.CATALYST_LIFE, 1, 1_000_000);
        String regeneration = fields.text("regeneration", base.getOrDefault("regeneration", ""));
        return new CatalystRule(
                id,
                spent,
                life,
                fields.integer("wear", 1, 1, life),
                fields.integer("extra_wear", 0, 0, life),
                fields.integer("minimum_efficiency", 75, 25, 100),
                regeneration.isEmpty() ? "" : ChemieraApi.key(regeneration));
    }

    /** A missing or explicitly disabled regeneration process has no recipe to display. */
    public Catalog.Process regenerationProcess() {
        var p = ChemieraApi.process(regeneration);
        return p != null
                        && p.itemsIn().stream().anyMatch(i -> i.id().equals(spent))
                        && p.itemsOut().stream()
                                .anyMatch(i -> i.id().equals(id) && i.guaranteedAmount() >= 1)
                ? p
                : null;
    }

    /** Number of batches at the recommended operating point. */
    public int batches() {
        return (life - 1) / wear + 1;
    }

    /**
     * Maps arbitrary durability to the existing 0..128 activity scale used by machines and menus.
     */
    public int activity(int used) {
        long remaining = Math.max(0, life - Math.max(0, used));
        return (int) ((remaining * ProcessMath.CATALYST_LIFE + life - 1) / life);
    }

    /** One extra wear increment per temperature or pressure step above the recipe set point. */
    public int afterBatch(int used, Catalog.Process p, ProcessMath.Settings point) {
        int extra =
                (p.heat() > 0 ? Math.max(0, point.heat() - p.heat()) : 0)
                        + (p.pressure() > 0 ? Math.max(0, point.pressure() - p.pressure()) : 0);
        return (int) Math.min(life, (long) Math.max(0, used) + wear + (long) extra * extraWear);
    }

    /** Returns null for a permanent catalyst. */
    public static CatalystRule find(String id) {
        return id.isEmpty() ? null : Gameplay.current().catalysts().get(id);
    }

    /** Tests the configured spent items, independently of their registry path. */
    public static boolean isSpent(String id) {
        return Gameplay.current().spentItems().contains(id);
    }

    /** Stable save key. Unmodified built-in and ordinary catalysts keep legacy key zero. */
    public static long key(String id) {
        CatalystRule rule = find(id);
        if (rule == null) return BASE.containsKey(id) ? -1 : 0;
        if (BASE.containsKey(id) && rule.equals(parse(id, new RuleFields(Map.of())))) return 0;
        String definition =
                rule.id
                        + "|"
                        + rule.spent
                        + "|"
                        + rule.life
                        + "|"
                        + rule.wear
                        + "|"
                        + rule.extraWear
                        + "|"
                        + rule.minimumEfficiency;
        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < definition.length(); i++)
            hash = (hash ^ definition.charAt(i)) * 0x100000001b3L;
        return hash == 0 ? 1 : hash;
    }
}
