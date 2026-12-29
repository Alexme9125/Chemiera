package com.chemiera.chera.data;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.machine.MachineLayout;
import java.util.*;
import org.junit.jupiter.api.Test;

final class CatalogTest {
    @Test
    void deepslateInputsMatchOnlyTheSameMineralAndNeverTwoLanes() {
        var mill = Catalog.builtin("spodumene_milling");
        var stone = mill.itemsIn().get(0);
        var deep = new Catalog.Part("chera:deepslate_spodumene", 1, 10000);
        assertTrue(mill.accepts(stone, deep.id()));
        assertTrue(mill.accepts(stone, stone.id()));
        assertFalse(mill.accepts(stone, "chera:deepslate_sphalerite"));
        assertFalse(mill.accepts(stone, "other:deepslate_spodumene"));
        var pair =
                new Catalog.Process(
                        "two_hosts",
                        "catalytic_pool",
                        List.of(stone, deep),
                        List.of(),
                        mill.itemsOut(),
                        List.of(),
                        "",
                        1,
                        1,
                        0,
                        0,
                        "mineral",
                        "",
                        "",
                        false);
        assertNull(pair.alternative(stone));
        assertFalse(pair.accepts(stone, deep.id()));
        assertTrue(pair.accepts(deep, deep.id()));
    }

    @Test
    void everyFluidHasTwoAtlasPathsAndATint() {
        for (var e : Catalog.entries()) {
            if (!e.kind().equals("fluid")) continue;
            var art = Catalog.fluidArt(e.id());
            assertTrue(art.still().matches("block/[a-z_]+_still"), e.id());
            assertEquals(art.still().replace("_still", "_flow"), art.flowing(), e.id());
            assertEquals(255, art.tint() >>> 24, e.id());
        }
        assertEquals("block/gas_still", Catalog.fluidArt("nitrogen").still());
        assertEquals("block/fluid_still", Catalog.fluidArt("liquid_air").still());
        assertEquals(0xff403334, Catalog.fluidArt("crude_oil").tint());
    }

    @Test
    void everyProcessFitsAndAllContentResolves() {
        var lines = new HashSet<String>();
        for (var row : Catalog.processes()) {
            var slots = MachineLayout.of(row.machine());
            assertEquals("machine", Catalog.entry(row.machine()).kind(), row.id());
            assertTrue(
                    slots.inputItems() >= row.itemsIn().size()
                            && slots.outputItems() >= row.itemsOut().size(),
                    row.id());
            assertTrue(
                    slots.inputFluids() >= row.fluidsIn().size()
                            && slots.outputFluids() >= row.fluidsOut().size(),
                    row.id());
            if (!row.catalyst().isBlank()) {
                assertTrue(slots.pool(), row.id());
                assertEquals("catalyst", Catalog.entry(row.catalyst().substring(6)).kind());
            }
            for (var lane :
                    List.of(row.itemsIn(), row.itemsOut(), row.fluidsIn(), row.fluidsOut())) {
                boolean fluid = lane == row.fluidsIn() || lane == row.fluidsOut();
                for (var part : lane) {
                    assertTrue(part.amount() <= (fluid ? MachineLayout.CAPACITY : 64), row.id());
                    if (part.id().startsWith("chera:")) {
                        var entry = Catalog.entry(part.id().substring(6));
                        assertNotNull(entry, row.id() + " " + part.id());
                        assertEquals(
                                fluid, entry.kind().equals("fluid"), row.id() + " " + part.id());
                    }
                    if (!row.eco()) assertFalse(part.id().startsWith("ecera:"), row.id());
                }
            }
            lines.add(row.group());
            assertSame(row, Catalog.process(row.id()));
        }
        assertEquals(
                Set.of(
                        "biomass",
                        "salts",
                        "inorganic",
                        "nitrogen",
                        "aluminium",
                        "mineral",
                        "specialty",
                        "coal",
                        "oils",
                        "petroleum",
                        "organic",
                        "polymer",
                        "electronics"),
                lines);
    }

    @Test
    void regeneratedCatalystsAlwaysHaveSpentForms() {
        for (var e : Catalog.entries())
            if (e.kind().equals("catalyst") && e.id().startsWith("advanced_")) {
                assertNotNull(Catalog.entry("spent_" + e.id()));
                assertTrue(
                        Catalog.processes().stream()
                                .filter(p -> !p.eco())
                                .anyMatch(
                                        p ->
                                                p.itemsIn().stream()
                                                                .anyMatch(
                                                                        i ->
                                                                                i.id().equals(
                                                                                                "chera:spent_"
                                                                                                        + e
                                                                                                                .id()))
                                                        && p.itemsOut().stream()
                                                                .anyMatch(
                                                                        i ->
                                                                                i.id().equals(
                                                                                                "chera:"
                                                                                                        + e
                                                                                                                .id()))),
                        e.id());
            }
    }
}
