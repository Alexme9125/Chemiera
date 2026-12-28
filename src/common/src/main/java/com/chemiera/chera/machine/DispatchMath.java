package com.chemiera.chera.machine;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic integral production planning and switchboard limits, independent of world state.
 */
final class DispatchMath {
    static final int MAX_ORDER = 8000;
    static final int MAX_OPTIONS = 8;
    static final int MAX_POWER = 4096;

    private DispatchMath() {}

    /** A completed batch can consume a delivery before the next inventory poll. */
    static int outstanding(int ordered, int previous, int used, int present) {
        int arrived = Math.max(0, present + used - previous);
        return Math.max(0, ordered - arrived);
    }

    record Route(String id, int output, int ticks, int material, long energy) {
        Route {
            if (id == null || id.isEmpty() || output < 1 || ticks < 1 || material < 0 || energy < 0)
                throw new IllegalArgumentException("Invalid batch");
        }
    }

    record Lot(String id, int count) {}

    // Compute the cheapest whole-batch cover of each remaining quantity. Only a finished
    // batch can discharge demand. The final batch may overproduce and leave usable stock.
    static List<Lot> plan(List<Route> routes, int quantity, int policy) {
        if (routes.isEmpty() || quantity <= 0) return List.of();
        if (quantity > MAX_ORDER || routes.size() > MAX_OPTIONS || policy < 0 || policy > 2)
            throw new IllegalArgumentException("Order outside controller limits");
        if (routes.size() == 1) {
            Route r = routes.get(0);
            return List.of(new Lot(r.id(), 1 + (quantity - 1) / r.output()));
        }
        long[] ticks = new long[quantity + 1],
                material = new long[quantity + 1],
                energy = new long[quantity + 1];
        int[] choice = new int[quantity + 1];
        for (int q = 1; q <= quantity; ++q) {
            for (int i = 0; i < routes.size(); ++i) {
                Route r = routes.get(i);
                int prev = Math.max(0, q - r.output());
                long t = ticks[prev] + r.ticks(), m = material[prev] + r.material();
                long e =
                        r.energy() > Long.MAX_VALUE - energy[prev]
                                ? Long.MAX_VALUE
                                : energy[prev] + r.energy();
                boolean better =
                        switch (policy) {
                            case 1 -> cheaper(m, t, e, material[q], ticks[q], energy[q]);
                            case 2 -> cheaper(e, m, t, energy[q], material[q], ticks[q]);
                            default -> cheaper(t, m, e, ticks[q], material[q], energy[q]);
                        };
                if (i == 0 || better) {
                    choice[q] = i;
                    ticks[q] = t;
                    material[q] = m;
                    energy[q] = e;
                }
            }
        }
        int[] batches = new int[routes.size()];
        for (int q = quantity; q > 0; q -= routes.get(choice[q]).output()) ++batches[choice[q]];
        var lots = new ArrayList<Lot>();
        for (int i = 0; i < batches.length; i++)
            if (batches[i] > 0) lots.add(new Lot(routes.get(i).id(), batches[i]));
        return List.copyOf(lots);
    }

    private static boolean cheaper(long a, long b, long c, long d, long e, long f) {
        return a < d || a == d && (b < e || b == e && c < f);
    }

    // Allocate before FE settlement, so cable iteration order can never bypass priority.
    static void allocate(long available, int[] priority, int[] cap, int first, int[] result) {
        int left = (int) Math.max(0, Math.min(MAX_POWER, available));
        for (int rank = -1; rank < 4; ++rank) {
            for (int i = 0; i < 4; ++i) {
                if ((first == i ? -1 : priority[i]) != rank) continue;
                result[i] = Math.min(left, Math.max(0, cap[i]));
                left -= result[i];
            }
        }
    }
}
