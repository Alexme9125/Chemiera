package com.chemiera.chera.api;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.data.Catalog.Part;
import com.chemiera.chera.data.Catalog.Process;
import com.chemiera.chera.machine.ProcessMath;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ChemieraApiTest {
    private static Process recipe(String id, int cost) {
        return new Process(
                id,
                "slow_mill",
                List.of(new Part("minecraft:cobblestone", 1, 10000)),
                List.of(),
                List.of(new Part("minecraft:gravel", 1, 10000, 1, 1250)),
                List.of(),
                "",
                20,
                cost,
                0,
                0,
                "mineral",
                "",
                "example",
                false);
    }

    @AfterEach
    void reset() {
        Catalog.clearRemote();
        ChemieraApi.clearDatapack();
        for (String owner : List.of("pack", "demo", "zeta", "alpha"))
            ChemieraApi.configure(owner, b -> {});
    }

    @Test
    void defaultsThenJavaThenPackThenWithdrawal() {
        var original = Catalog.process("chera:plant_pyrolysis");
        assertNotNull(original);
        ChemieraApi.configure(
                "demo",
                r -> {
                    r.add(recipe("stone", 10));
                    r.replace(recipe("chera:plant_pyrolysis", 15));
                    r.disable("chera:kelp_pyrolysis");
                });
        assertEquals(10, Catalog.process("demo:stone").fe());
        assertEquals(15, Catalog.process("plant_pyrolysis").fe());
        assertNull(Catalog.process("kelp_pyrolysis"));
        var updates = new AtomicInteger();
        ChemieraApi.applyDatapack(
                List.of(recipe("demo:stone", 20)),
                Set.of("chera:plant_pyrolysis"),
                p -> {},
                false,
                updates::incrementAndGet);
        assertNull(Catalog.process("plant_pyrolysis"));
        assertEquals(20, Catalog.process("demo:stone").fe());
        assertFalse(ChemieraApi.processes().stream().anyMatch(Process::eco));
        Catalog.refresh();
        assertEquals(20, Catalog.process("demo:stone").fe());
        ChemieraApi.configure("demo", r -> r.add(recipe("stone", 30)));
        assertEquals(1, updates.get());
        assertEquals(20, Catalog.process("demo:stone").fe());
        ChemieraApi.clearDatapack();
        assertEquals(30, Catalog.process("demo:stone").fe());
        assertEquals(original, Catalog.process("plant_pyrolysis"));
        ChemieraApi.configure("demo", r -> {});
        assertNull(Catalog.process("demo:stone"));
    }

    @Test
    void failedBatchAndMissingTargetsPreserveIdentity() {
        ChemieraApi.configure("demo", r -> r.add(recipe("stone", 10)));
        var original = ChemieraApi.processes();
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        ChemieraApi.configure(
                                "demo",
                                r -> {
                                    r.add(recipe("stone", 15));
                                    r.add(recipe("demo:stone", 16));
                                }));
        assertThrows(
                IllegalArgumentException.class,
                () -> ChemieraApi.configure("demo", r -> r.add(recipe("another:foreign", 12))));
        assertThrows(
                IllegalArgumentException.class,
                () -> ChemieraApi.configure("demo", r -> r.disable("bad:missing")));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        ChemieraApi.applyDatapack(
                                List.of(recipe("demo:stone", 11)),
                                Set.of(),
                                p -> {
                                    throw new IllegalArgumentException("unknown");
                                },
                                false,
                                () -> {}));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        ChemieraApi.applyDatapack(
                                List.of(recipe("demo:stone", 11)),
                                Set.of("demo:stone"),
                                p -> {},
                                true,
                                () -> {}));
        assertSame(original, Catalog.processes());
        assertEquals(10, Catalog.process("demo:stone").fe());
        assertThrows(UnsupportedOperationException.class, () -> original.clear());
    }

    @Test
    void registrationOrderAndConflictingDefaults() {
        ChemieraApi.configure("zeta", r -> r.add(recipe("test", 30)));
        ChemieraApi.configure("alpha", r -> r.add(recipe("test", 30)));
        var first = ChemieraApi.forMachine("slow_mill");
        assertTrue(
                first.indexOf(Catalog.process("alpha:test"))
                        < first.indexOf(Catalog.process("zeta:test")));
        ChemieraApi.configure("demo", r -> r.disable("chera:wood_pyrolysis"));
        assertThrows(
                IllegalArgumentException.class,
                () -> ChemieraApi.configure("pack", r -> r.replace(recipe("wood_pyrolysis", 12))));
        assertNull(Catalog.process("wood_pyrolysis"));
    }

    @Test
    void badLayoutAndIdentifiersAreRefused() {
        for (String id :
                List.of("", "../x", "a:b/../c", "myaddon:Bad", "a:/x", "a:x//y", "a:x/", "a:b:c"))
            assertThrows(IllegalArgumentException.class, () -> ChemieraApi.key(id));
        var ok = recipe("external:recipe", 10);
        for (String machine : List.of("pumpjack", "drilling_rig", "filter", "unknown")) {
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            ChemieraApi.validate(
                                    new Process(
                                            ok.id(),
                                            machine,
                                            ok.itemsIn(),
                                            ok.fluidsIn(),
                                            ok.itemsOut(),
                                            ok.fluidsOut(),
                                            "",
                                            20,
                                            32,
                                            0,
                                            0,
                                            ok.group(),
                                            "",
                                            "",
                                            false)));
        }
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        ChemieraApi.validate(
                                new Process(
                                        ok.id(),
                                        ok.machine(),
                                        ok.itemsIn(),
                                        ok.fluidsIn(),
                                        ok.itemsOut(),
                                        ok.fluidsOut(),
                                        "minecraft:iron_ingot",
                                        20,
                                        32,
                                        1,
                                        0,
                                        ok.group(),
                                        "",
                                        "",
                                        false)));
        var zero = recipe("external:powered_elsewhere", 0);
        assertEquals(0, ProcessMath.forecast(zero, new ProcessMath.Settings(0, 0), 128).total());
    }

    @Test
    void activeServerAndRemoteSnapshotsDoNotLeakAcrossDisconnect() {
        var before = Catalog.processes();
        var foreign = recipe("pack:rock/crack", 13);
        Catalog.useRemote(List.of(foreign));
        assertEquals(List.of(foreign), Catalog.processes());
        assertEquals(foreign, Catalog.process(foreign.id()));
        assertEquals(List.of(foreign), ChemieraApi.forMachine("slow_mill"));
        assertThrows(
                IllegalArgumentException.class, () -> Catalog.useRemote(List.of(foreign, foreign)));
        assertEquals(foreign, Catalog.process(foreign.id()));
        Catalog.clearRemote();
        assertSame(before, Catalog.processes());
        assertNull(Catalog.process(foreign.id()));
    }
}
