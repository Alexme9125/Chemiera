package com.chemiera.chera.vehicle;

import java.util.UUID;

/**
 * A short, operator-bound lease. Only held input produces motion, never a saved switch. One-shot
 * keys are accumulated until the next server tick and cannot repeat in the same tick.
 */
final class Driver {
    static final int FORWARD = 1,
            BACK = 2,
            LEFT = 4,
            RIGHT = 8,
            WORK = 16,
            ASSIST = 32,
            RAISE = 64,
            LOWER = 128,
            AUX = 256,
            HOLD = 512;
    static final int STEADY = FORWARD | BACK | LEFT | RIGHT | WORK;
    static final int EDGES = ASSIST | RAISE | LOWER | AUX | HOLD;
    private UUID last;
    private int held, pending, heartbeat;
    private boolean blocked;

    void accept(UUID id, int now, int keys) {
        if (!id.equals(last)) clear();
        last = id;
        held = keys & STEADY;
        if (held == 0) blocked = false;
        pending |= keys & EDGES;
        heartbeat = now;
    }

    int poll(UUID id, int now) {
        if (last == null || !last.equals(id) || now - heartbeat > 7 || now < heartbeat) {
            clear();
            return 0;
        }
        int edges = pending;
        pending = 0;
        return edges | (blocked ? 0 : held);
    }

    void brake() {
        blocked = true;
    }

    boolean blocked() {
        return blocked;
    }

    void clear() {
        blocked = false;
        held = 0;
        pending = 0;
        last = null;
    }

    static float cardinal(float yaw) {
        return Math.round(yaw / 90f) * 90f;
    }

    static int axis(int keys, int positive, int negative) {
        return ((keys & positive) != 0 ? 1 : 0) - ((keys & negative) != 0 ? 1 : 0);
    }
}
