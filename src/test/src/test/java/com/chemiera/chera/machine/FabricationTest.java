package com.chemiera.chera.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import java.util.List;
import org.junit.jupiter.api.Test;

class FabricationTest {
    @Test
    void purityThresholdsNeverOverpromise() {
        for (int q = 0; q <= 100; q++) {
            int fast = Fabrication.yieldAt(q, false);
            assertEquals(q < 60 ? 0 : q < 80 ? 2 : q < 95 ? 3 : 4, fast);
            assertEquals(q < 95 ? 0 : 4, Fabrication.yieldAt(q, true));
            if (fast > 0) assertTrue(q >= Fabrication.threshold(fast));
        }
    }

    @Test
    void filtersAndRealLoadDetermineCapacity() {
        var empty = new Fabrication.Air(120, 1, 0, false);
        var expanded = new Fabrication.Air(120, 4, 0, false);
        int q = 0, clean = 0;
        for (int t = 0; t < 100; t++) {
            q = empty.refresh(q);
            clean = expanded.refresh(clean);
        }
        assertEquals(2, Fabrication.yieldAt(q, false));
        assertEquals(4, Fabrication.yieldAt(clean, false));
        assertTrue(expanded.demand() > empty.demand());
        assertTrue(new Fabrication.Air(120, 1, 3, false).refresh(q) < q);
        assertTrue(new Fabrication.Air(120, 4, 0, true).refresh(clean) < 95);
        assertThrows(IllegalArgumentException.class, () -> new Fabrication.Air(1, 0, 0, false));
    }

    @Test
    void eachDesignHasACompleteAndReusableManufacturingPath() {
        for (String key : Fabrication.CHIPS) {
            assertEquals("electronic_workbench", Catalog.builtin("prototype_" + key).machine());
            var mask = Catalog.builtin("mask_" + key);
            var expose = Catalog.builtin("expose_" + key);
            assertEquals(mask.itemsIn().get(0), mask.itemsOut().get(1));
            assertEquals(mask.itemsOut().get(0), expose.itemsIn().get(1));
            assertEquals(expose.itemsIn().get(1), expose.itemsOut().get(1));
            var dice = Catalog.builtin("dice_" + key);
            assertEquals(expose.itemsOut().get(0), dice.itemsIn().get(0));
            var normal = Catalog.builtin("package_" + key);
            var fast = Catalog.builtin("package_" + key + "_fast");
            assertEquals(normal.itemsOut(), fast.itemsOut());
            assertTrue(fast.ticks() < normal.ticks());
            assertEquals(dice.itemsOut().get(0).id(), normal.itemsIn().get(0).id());
            var base =
                    new ProcessMath.Forecast(
                            dice.ticks(), dice.fe(), dice.itemsOut(), dice.fluidsOut());
            for (int n = 2; n <= 4; n++) {
                var lot = Fabrication.forecast(base, n);
                assertEquals(List.of(new Part("chera:" + key + "_die", n, 10000)), lot.items());
                assertEquals(base.total(), lot.total());
                assertEquals(base.fluids(), lot.fluids());
            }
        }
        for (String id : Fabrication.DRAWINGS) {
            var bench = Catalog.builtin("electronic_workbench_" + id);
            for (String station : List.of("soldering_machine", "smart_assembler")) {
                var auto = Catalog.builtin(station + "_" + id);
                assertEquals(bench.itemsIn(), auto.itemsIn());
                assertEquals(bench.itemsOut(), auto.itemsOut());
            }
        }
    }
}
