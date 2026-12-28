package com.chemiera.chera.data;

import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.api.RecoveryRule;
import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;

/** A finite deposit shared by all surface wells in one 128 by 128 region. */
public final class OilField {
    public static final int WATER = 1, GAS = 2, CHEMICAL = 4;
    private final int initial;
    private int remaining, used, tranche;
    private final Set<String> history = new TreeSet<>();
    private long lastTick = Long.MIN_VALUE, owner, leaseUntil = Long.MIN_VALUE;
    private int allowance;

    /** The initial recoverable volume in mB is fixed by world and region. */
    public OilField(int initial) {
        this(initial, initial, 0, initial);
    }

    /** Restores a saved field. Transient throughput and job leases never create reserves. */
    public OilField(int initial, int remaining, int used, int tranche) {
        this(initial, remaining, used, tranche, Set.of());
    }

    /** Restores every previously applied addon ID, including methods no longer installed. */
    public OilField(int initial, int remaining, int used, int tranche, Collection<String> methods) {
        for (String key : methods) {
            if (!history.add(RecoveryRule.historyKey(key)))
                throw new IllegalArgumentException("Duplicate recovery ID " + key);
        }
        if (initial <= 0
                || remaining < 0
                || tranche <= 0
                || remaining > tranche
                || tranche > initial
                || (used & 7) != used) throw new IllegalArgumentException("Invalid reservoir data");
        this.initial = initial;
        this.remaining = remaining;
        this.used = used;
        this.tranche = tranche;
    }

    /** Stable signed coordinate key; adjacent negative coordinates stay in the same field. */
    public static long region(int x, int z) {
        return key(x >> 7, z >> 7);
    }

    public static long key(int x, int z) {
        return (long) x << 32 | (z & 0xffffffffL);
    }

    /** Empty regions have zero initial volume. */
    public static int initial(long seed, long region) {
        var random =
                new java.util.Random(
                        seed
                                ^ (region >> 32) * 341873128712L
                                ^ ((int) region) * 132897987541L
                                ^ 0x43524552414cL);
        return random.nextInt(100) < 42 ? (480 + random.nextInt(901)) * 1000 : 0;
    }

    public int initial() {
        return initial;
    }

    public int remaining() {
        return remaining;
    }

    public int used() {
        return used;
    }

    public int tranche() {
        return tranche;
    }

    /** Qualified addon IDs. Old methods continue to use the exact historical bit mask. */
    public Set<String> history() {
        return Set.copyOf(history);
    }

    /** Monotonic recovery generation, including disabled methods. */
    public int passes() {
        return Integer.bitCount(used) + history.size();
    }

    /** Once a treatment succeeds its ID remains spent, even after a data pack reload. */
    public boolean spent(String id) {
        int bit = RecoveryRule.legacyBit(id);
        return bit == 0 ? history.contains(id) : (used & bit) != 0;
    }

    /** Considers all active methods, including ones supplied after first exploitation. */
    public boolean depleted() {
        return depleted(Gameplay.current().recovery().values());
    }

    /** Evaluates a single immutable rules snapshot for an entire pump tick. */
    public boolean depleted(Collection<RecoveryRule> active) {
        if (remaining != 0) return false;
        for (var method : active) if (!spent(method.id())) return false;
        return true;
    }

    /** Millibuckets per second shared by all working pumps; always drain the last partial batch. */
    public int rate() {
        if (remaining == 0) return 0;
        int peak = 600 + initial / 2500;
        return Math.min(remaining, (int) (peak * (1L + 4L * remaining / tranche) / 5));
    }

    /** One budget per game second even with staggered pumps. */
    public int take(long tick, int requested) {
        if (requested <= 0) return 0;
        long second = Math.floorDiv(tick, 20);
        if (lastTick != second) {
            lastTick = second;
            allowance = rate();
        }
        int n = Math.min(Math.min(requested, allowance), remaining);
        remaining -= n;
        allowance -= n;
        return n;
    }

    /** Preserves the original bit-based lease API for pre-extension callers. */
    public boolean reserve(long tick, long well, int method) {
        return reserve(tick, well, RecoveryRule.original(method));
    }

    /**
     * Allows a single well to work on the next recovery pass. All pumps run on the server thread.
     */
    public boolean reserve(long tick, long well, RecoveryRule method) {
        if (remaining != 0 || method == null || spent(method.id())) return false;
        if (leaseUntil >= tick && owner != well) return false;
        owner = well;
        leaseUntil = tick + 2;
        return true;
    }

    /** Preserves the original bit-based recovery API. */
    public boolean recover(long tick, long well, int method) {
        return recover(tick, well, RecoveryRule.original(method));
    }

    /**
     * Commits the finite treatment atomically and calculates its volume from the original field.
     */
    public boolean recover(long tick, long well, RecoveryRule method) {
        if (!reserve(tick, well, method)) return false;
        int bit = RecoveryRule.legacyBit(method.id());
        if (bit == 0) history.add(method.id());
        else used |= bit;
        tranche = Math.max(1, (int) ((long) initial * method.percent() / 100));
        remaining = tranche;
        leaseUntil = Long.MIN_VALUE;
        return true;
    }
}
