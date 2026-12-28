package com.chemiera.chera.machine;

import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.machine.ProcessMath.Forecast;
import java.util.List;

/** Bounded cleanroom model shared by the server, production planner and preview panel. */
public final class Fabrication {
    private Fabrication() {}

    /** Stable bits, independent of the sort order of the live recipe book. Append new drawings. */
    public static final List<String> DRAWINGS =
            List.of(
                    "redstone",
                    "silicon",
                    "germanium",
                    "si_control",
                    "ge_control",
                    "laminate",
                    "integrated");

    /** Each die type has a different live commissioning target. */
    public static final List<String> CHIPS =
            List.of("power", "logic", "memory", "signal", "processor");

    /** A controller filters a shared volume. Busy machines also contribute airborne particles. */
    public record Air(int volume, int filters, int running, boolean breached) {
        public Air {
            if (volume < 1 || filters < 1 || running < 0)
                throw new IllegalArgumentException("Invalid cleanroom");
        }

        /** FE per tick, charged even while waiting to meet a requested grade. */
        public int demand() {
            return 12 + filters * 8 + (volume + 7) / 8;
        }

        /** One ten-tick sample. An open single door introduces a short pulse of dirt. */
        public int refresh(int purity) {
            int capacity = Math.min(100, 55 + filters * 1600 / volume);
            int growth = Math.max(1, Math.min(10, filters * 240 / volume));
            return Math.max(
                    0, Math.min(capacity, purity + (breached ? -20 : growth - 2 * running)));
        }
    }

    /** Minimum purity for the number of good dies promised by the active batch. */
    public static int threshold(int count) {
        return switch (count) {
            case 4 -> 95;
            case 3 -> 80;
            case 2 -> 60;
            default -> 101;
        };
    }

    /** Zero signals an inhibited start. A material-saving order waits for maximum recovery. */
    public static int yieldAt(int purity, boolean conserve) {
        for (int n = 4; n >= 2; n--)
            if (purity >= threshold(n)) return n;
            else if (conserve) break;
        return 0;
    }

    /** Replace only the built-in dicing yield. The same reservation is restored after a restart. */
    public static Forecast forecast(Forecast base, int yield) {
        if (yield < 2 || yield > 4 || base.items().size() != 1) return base;
        Part die = base.items().get(0);
        if (!die.id().startsWith("chera:") || !die.id().endsWith("_die") || die.amount() != 4)
            return base;
        return new Forecast(
                base.ticks(), base.fe(), List.of(new Part(die.id(), yield, 10000)), base.fluids());
    }
}
