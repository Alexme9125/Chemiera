package com.chemiera.chera.api;

import com.chemiera.chera.data.LegacyMaterials;
import java.util.Comparator;
import java.util.Map;

/**
 * One finite recovery pass per reservoir. Only the qualified ID identifies a completed pass.
 * Quantities, performance settings and priority may change without issuing a second pass.
 */
public record RecoveryRule(
        String id,
        String item,
        int count,
        String fluid,
        int amount,
        int ticks,
        int fePerTick,
        int percent,
        int priority) {
    /** Lower numbers run first. Resolve equal priorities by the full, locale-independent ID. */
    public static final Comparator<RecoveryRule> ORDER =
            Comparator.comparingInt(RecoveryRule::priority).thenComparing(RecoveryRule::id);

    private static final RecoveryRule WATER =
            new RecoveryRule("chera:water", "", 0, "minecraft:water", 4000, 300, 128, 30, 10);
    private static final RecoveryRule GAS =
            new RecoveryRule("chera:gas", "chera:gas_injector", 1, "", 0, 300, 128, 45, 20);
    private static final RecoveryRule CHEMICAL =
            new RecoveryRule(
                    "chera:chemical", "chera:displacement_agent", 1, "", 0, 300, 128, 60, 30);

    /** Verifies amounts and identifiers even for rules constructed directly in Java. */
    public RecoveryRule {
        RuleFields.resource(id);
        if (!item.isEmpty()) RuleFields.resource(item);
        if (!fluid.isEmpty()) RuleFields.resource(fluid);
        if (item.isEmpty() && fluid.isEmpty()
                || item.isEmpty() != (count == 0)
                || fluid.isEmpty() != (amount == 0)
                || count < 0
                || count > 64
                || amount < 0
                || amount > 8_000
                || ticks < 1
                || ticks > 1_000_000
                || fePerTick < 0
                || fePerTick > 1_000_000
                || percent < 1
                || percent > 100
                || priority < 0
                || priority > 10_000)
            throw new IllegalArgumentException("Invalid oil recovery " + id);
    }

    /** The three historical treatment IDs. Empty maps use the defaults above. */
    public static Map<String, Map<String, String>> defaults() {
        return Map.of(WATER.id(), Map.of(), GAS.id(), Map.of(), CHEMICAL.id(), Map.of());
    }

    /** Legacy bit for a historical ID. Addons have persistent string keys and no bit. */
    public static int legacyBit(String id) {
        return switch (id) {
            case "chera:water" -> 1;
            case "chera:gas" -> 2;
            case "chera:chemical" -> 4;
            default -> 0;
        };
    }

    /** Original method for migrating old pump progress and the saved three-bit history. */
    public static RecoveryRule original(int bit) {
        return switch (bit) {
            case 1 -> WATER;
            case 2 -> GAS;
            case 4 -> CHEMICAL;
            default -> null;
        };
    }

    /** Validates an archive key without requiring its data pack to be present. */
    public static String historyKey(String id) {
        if (legacyBit(id) != 0)
            throw new IllegalArgumentException("Duplicate legacy recovery " + id);
        return RuleFields.resource(id);
    }

    /** Parses an addon method or an override of a historical procedure. */
    public static RecoveryRule parse(String id, RuleFields fields) {
        var old = original(legacyBit(id));
        var item = fields.material("item", old == null ? "" : old.item());
        var fluid = fields.material("fluid", old == null ? "" : old.fluid());
        return new RecoveryRule(
                id,
                item,
                fields.integer("count", item.isEmpty() ? 0 : 1, 0, 64),
                fluid,
                fields.integer("amount", fluid.isEmpty() ? 0 : old == WATER ? 4000 : 1000, 0, 8000),
                fields.integer("ticks", 300, 1, 1_000_000),
                fields.integer("fe_per_tick", 128, 0, 1_000_000),
                fields.integer("percent", old == null ? 30 : old.percent(), 1, 100),
                fields.integer("priority", old == null ? 100 : old.priority(), 0, 10_000));
    }

    /** Item key after applying the current Machinera compatibility mapping. */
    public String materialItem() {
        return LegacyMaterials.canonical(item);
    }

    /** Fluid key after applying the current Machinera compatibility mapping. */
    public String materialFluid() {
        return LegacyMaterials.canonical(fluid);
    }

    /** Stable unfinished-job marker. Reordering methods does not invalidate paid work. */
    public long executionKey() {
        int bit = legacyBit(id);
        var old = original(bit);
        if (old != null
                && item.equals(old.item())
                && fluid.equals(old.fluid())
                && count == old.count()
                && amount == old.amount()
                && ticks == old.ticks()
                && fePerTick == old.fePerTick()
                && percent == old.percent()) return bit;
        String body =
                id + "|" + item + "|" + count + "|" + fluid + "|" + amount + "|" + ticks + "|"
                        + fePerTick + "|" + percent;
        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < body.length(); i++) hash = (hash ^ body.charAt(i)) * 0x100000001b3L;
        return hash | Long.MIN_VALUE;
    }
}
