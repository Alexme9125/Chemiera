package com.chemiera.chera.data;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

final class LegacyMaterialsTest {
    @Test
    void legacyStockIsRetainedAndOnlyProductsChangeWithTheHost() {
        var current = Catalog.processes();
        var registration = Catalog.entries();
        try {
            var missing = LegacyMaterials.materials().keySet();
            assertTrue(LegacyMaterials.select(missing));
            Catalog.refresh();
            assertEquals(registration, Catalog.entries());
            assertFalse(LegacyMaterials.select(missing));
            assertEquals(current.size(), Catalog.processes().size());
            int remapped = 0;
            for (var old : current) {
                var adapted = Catalog.process(old.id());
                assertNotNull(adapted, old.id());
                assertEquals(old.fe(), adapted.fe());
                assertEquals(old.ticks(), adapted.ticks());
                for (var lane :
                        List.of(
                                adapted.fluidsIn(),
                                adapted.fluidsOut(),
                                adapted.itemsIn(),
                                adapted.itemsOut())) {
                    for (var p : lane) {
                        assertEquals(p.id(), LegacyMaterials.canonical(p.id()));
                        if (p.id().startsWith("chera:legacy_")) {
                            assertNotNull(Catalog.entry(p.id().substring(6)));
                            remapped++;
                        }
                    }
                }
            }
            assertTrue(remapped > 35);
            assertEquals(1, Catalog.process("cobalt_precipitation").itemsOut().get(0).bonus());
            assertEquals(
                    "chera:legacy_sulfuric_acid", LegacyMaterials.canonical("mhera:sulfuric_acid"));
            assertEquals("mhera:hydrogen", LegacyMaterials.canonical("mhera:hydrogen"));
            assertFalse(LegacyMaterials.hidden("legacy_ethanol_cell"));
            assertTrue(LegacyMaterials.select(Set.of("gypsum_dust")));
            Catalog.refresh();
            assertEquals(
                    "mhera:sulfuric_acid", LegacyMaterials.canonical("chera:legacy_sulfuric_acid"));
            assertEquals(
                    "chera:legacy_gypsum_dust", LegacyMaterials.canonical("mhera:gypsum_dust"));
            assertEquals("mhera:ethanol", LegacyMaterials.canonical("chera:legacy_ethanol"));
            assertTrue(LegacyMaterials.hidden("legacy_ethanol_cell"));
        } finally {
            LegacyMaterials.select(Set.of());
            Catalog.refresh();
        }
        assertEquals(current, Catalog.processes());
        assertEquals(registration, Catalog.entries());
    }
}
