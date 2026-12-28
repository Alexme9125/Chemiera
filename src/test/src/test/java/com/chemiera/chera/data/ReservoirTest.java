package com.chemiera.chera.data;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

final class ReservoirTest {
    @Test
    void signedRegionsShareOneSeededReserve() {
        assertEquals(OilField.region(-128, -128), OilField.region(-1, -1));
        assertEquals(OilField.region(0, 0), OilField.region(127, 127));
        assertNotEquals(OilField.region(-1, 0), OilField.region(0, 0));
        assertNotEquals(OilField.region(128, 0), OilField.region(127, 0));
        var keys = new HashSet<Long>();
        int fields = 0;
        for (int x = -15; x <= 15; x++)
            for (int z = -15; z <= 15; z++) {
                var key = OilField.key(x, z);
                assertTrue(keys.add(key));
                int n = OilField.initial(1024, key);
                assertEquals(
                        n, OilField.initial(1024, OilField.region(x * 128 + 83, z * 128 + 115)));
                if (n > 0) {
                    assertTrue(n >= 480000 && n <= 1380000 && n % 1000 == 0);
                    ++fields;
                }
            }
        assertTrue(fields > 0 && fields < keys.size());
    }

    @Test
    void staggeredPumpsCannotMultiplyFlowOrBypassCommit() {
        var f = new OilField(1000000);
        int rate = f.rate();
        assertFalse(f.reserve(0, 1, 1));
        assertEquals(49, f.take(1, 49));
        assertEquals(rate - 49, f.take(19, Integer.MAX_VALUE));
        assertEquals(0, f.take(19, 1));
        assertEquals(f.rate(), f.take(20, Integer.MAX_VALUE));
        f = new OilField(480000, 0, 0, 480000);
        assertFalse(f.reserve(25, 9, 3));
        assertFalse(f.reserve(25, 9, 8));
        assertTrue(f.reserve(25, 9, 1));
        assertFalse(f.reserve(27, 3, 2));
        assertFalse(f.recover(27, 3, 4));
        assertTrue(f.recover(28, 3, 4));
        assertFalse(f.recover(29, 9, 1));
        assertEquals(288000, f.remaining());
    }

    @Test
    void everyRecoveryOrderIsFiniteAcrossRestarts() {
        int[] order = {1, 2, 4};
        for (int a : order)
            for (int b : order)
                if (a != b) {
                    var f = new OilField(733000);
                    int total = 0;
                    long tick = 0;
                    for (int method : new int[] {a, b, 7 - a - b, 0}) {
                        int last = Integer.MAX_VALUE;
                        while (f.remaining() != 0) {
                            int limit = f.rate();
                            assertTrue(limit > 0 && limit <= last);
                            last = limit;
                            tick += 20;
                            total += f.take(tick, 15) + f.take(tick + 19, 10000);
                        }
                        f = reload(f);
                        for (int m : order)
                            if ((f.used() & m) != 0) assertFalse(f.recover(tick + 20, 44, m));
                        if (method != 0) {
                            assertFalse(f.depleted());
                            assertTrue(f.recover(tick + 20, 42, method));
                            f = reload(f);
                        }
                    }
                    assertEquals(733000 * 235 / 100, total);
                    assertTrue(f.depleted());
                    assertEquals(0, f.take(tick + 40, 1000));
                    assertEquals(7, f.used());
                }
    }

    private static OilField reload(OilField f) {
        return new OilField(f.initial(), f.remaining(), f.used(), f.tranche());
    }

    @Test
    void rejectCorruptSaveData() {
        assertThrows(IllegalArgumentException.class, () -> new OilField(1000, 900, 2, 450));
        assertThrows(IllegalArgumentException.class, () -> new OilField(1000, 0, 8, 1000));
    }
}
