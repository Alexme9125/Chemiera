package com.chemiera.chera.data;

/** One surveyed ore body. Coordinates, not the drilling equipment, identify a deposit. */
public final class DeepDeposit {
    /** A stable field grid. An old sector must never change resource when the table grows. */
    public static final int WIDTH = 128;

    public static final int POOR_INTERVAL = 1000;
    public static final int CYCLE = 960;
    public static final int POWER = 96;

    /** Disjoint rich and lean outputs keep by-products out of the primary extraction route. */
    public record Yield(String id, int quantity, boolean pulp) {
        static Yield solid(String id, int quantity) {
            return new Yield(id, quantity, false);
        }

        static Yield pulp(String path) {
            return new Yield("chera:" + path, 1000, true);
        }
    }

    /** The index is also sent to the local machine display. */
    public enum Resource {
        COAL("minecraft:coal", 18, 12),
        IRON("minecraft:raw_iron", 8, 3),
        COPPER("minecraft:raw_copper", 10, 4),
        TIN("mhera:raw_tin", 8, 3),
        LEAD("mhera:raw_lead", 8, 3),
        LITHIUM("chera:spodumene", 5, 2),
        APATITE("chera:apatite_ore", 5, 2),
        MANGANESE("chera:pyrolusite", 5, 2),
        LIMESTONE("chera:limestone", 12, 5),
        PLATINUM_GROUP(Yield.pulp("pgm_pulp"), Yield.pulp("lean_pgm_pulp")),
        NICKEL(Yield.solid("chera:nickel_copper_sulfide", 3), Yield.pulp("lean_nickel_pulp")),
        BAUXITE(Yield.solid("chera:bauxite", 3), Yield.pulp("lean_bauxite_pulp"));

        public final Yield rich;
        public final Yield poor;

        Resource(String id, int rich, int poor) {
            this(Yield.solid(id, rich), Yield.solid(id, poor));
        }

        Resource(Yield rich, Yield poor) {
            this.rich = rich;
            this.poor = poor;
        }
    }

    public final Resource resource;
    public final int initial;
    private int remaining;
    private long nextPoor;

    /** Coordinates at negative boundaries are assigned to the sector on their left. */
    public static long sector(int x, int z) {
        return (long) Math.floorDiv(x, WIDTH) << 32 | (Math.floorDiv(z, WIDTH) & 0xffffffffL);
    }

    /** Unworked fields need no saved entry. Both axes influence the deterministic mix. */
    public DeepDeposit(long seed, long sector) {
        long x = seed ^ ((sector >> 32) * 341873128712L + (int) sector * 132897987541L);
        x = (x ^ x >>> 30) * 0xbf58476d1ce4e5b9L;
        x = (x ^ x >>> 27) * 0x94d049bb133111ebL;
        x ^= x >>> 31;
        resource = Resource.values()[Math.floorMod(x, 12)];
        initial = 96 + Math.floorMod(x >>> 12, 97);
        remaining = initial;
    }

    /** Restores only the finite reserve and the next shared extraction time. */
    public void restore(long available, long next) {
        remaining = (int) Math.max(0, Math.min(initial, available));
        nextPoor = Math.max(0, next);
    }

    public int remaining() {
        return remaining;
    }

    public long nextPoor() {
        return nextPoor;
    }

    public Yield output() {
        return remaining > 0 ? resource.rich : resource.poor;
    }

    /** Commit only after reserving power, mud and the complete item or fluid output. */
    public boolean extract(long time) {
        if (remaining > 0) {
            if (--remaining == 0) nextPoor = time + POOR_INTERVAL;
            return true;
        }
        if (time < nextPoor) return false;
        nextPoor = time + POOR_INTERVAL;
        return true;
    }
}
