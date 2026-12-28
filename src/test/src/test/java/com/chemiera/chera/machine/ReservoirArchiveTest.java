package com.chemiera.chera.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.api.Gameplay;
import com.chemiera.chera.data.OilField;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

final class ReservoirArchiveTest {
    @Test
    void originalFieldsAndWellsKeepTheExactBinaryRepresentation() {
        long[] saved = {
            1, 2, -87, 1_200_000, 0, 7, 720_000, 19, 833_000, 5, 1, 249_900, -123, 0, 901
        };
        var archive = ReservoirArchive.decode(saved);
        assertArrayEquals(saved, archive.encode());
        assertEquals(Set.of(-123L, 0L, 901L), archive.bores());
        var depleted = archive.fields().get(-87L);
        assertTrue(depleted.depleted());
        for (int bit : new int[] {1, 2, 4}) assertFalse(depleted.recover(100, 5, bit));
        assertTrue(archive.fields().get(19L).spent("chera:water"));
        var addon =
                Gameplay.decode(
                                Map.of(
                                        "recovery/bonus:wash",
                                        Map.of("fluid", "minecraft:water", "percent", "37")))
                        .recovery();
        assertFalse(depleted.depleted(addon.values()));
        assertTrue(depleted.recover(101, 5, addon.get("bonus:wash")));
        long[] upgraded = archive.encode();
        assertEquals(2, upgraded[0]);
        var loaded = ReservoirArchive.decode(upgraded);
        assertEquals(444_000, loaded.fields().get(-87L).remaining());
        assertTrue(loaded.fields().get(-87L).spent("bonus:wash"));
        assertFalse(loaded.fields().get(19L).spent("bonus:wash"));
        assertEquals(7, loaded.fields().get(-87L).used());
        assertEquals(archive.bores(), loaded.bores());
        assertArrayEquals(upgraded, loaded.encode());
    }

    @Test
    void historyUsesFullNamesAcrossManyUninstalledPacks() {
        var history = new TreeSet<String>();
        for (int i = 0; i < 132; i++) history.add("world:former/method_" + i);
        history.add("extra:" + "a".repeat(154));
        history.add("other:former/method_1");
        var archive =
                new ReservoirArchive(
                        Map.of(1L, new OilField(1_000_000, 0, 7, 230_000, history)), Set.of(19L));
        var restored = ReservoirArchive.decode(archive.encode()).fields().get(1L);
        assertEquals(history, restored.history());
        assertEquals(137, restored.passes());
        var rules =
                Gameplay.decode(
                        Map.of(
                                "recovery/world:former/method_1",
                                Map.of(
                                        "item",
                                        "minecraft:coal",
                                        "percent",
                                        "93",
                                        "priority",
                                        "1")));
        assertTrue(restored.depleted(rules.recovery().values()));
        assertFalse(restored.recover(50, 19, rules.recovery().get("world:former/method_1")));
        assertFalse(restored.spent("new:former/method_1"));
    }

    @Test
    void malformedHistoryCannotSilentlyReopenAWell() {
        var original =
                new ReservoirArchive(
                                Map.of(1L, new OilField(1000, 0, 7, 100, Set.of("x:foo"))),
                                Set.of())
                        .encode();
        for (int i = 0; i < original.length; i++) {
            var truncated = Arrays.copyOf(original, i);
            assertThrows(IllegalArgumentException.class, () -> ReservoirArchive.decode(truncated));
        }
        for (int offset : new int[] {0, 1, 2, 3, 4, 6, 7, 8, 9, 10, 11}) {
            var corrupt = original.clone();
            corrupt[offset] = -1;
            assertThrows(IllegalArgumentException.class, () -> ReservoirArchive.decode(corrupt));
        }
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        ReservoirArchive.decode(
                                new long[] {1, 2, 0, 1000, 1000, 0, 1000, 0, 1000, 1000, 0, 1000}));
        assertThrows(
                IllegalArgumentException.class,
                () -> new OilField(1000, 0, 7, 100, Set.of("chera:gas")));
        assertThrows(
                IllegalArgumentException.class,
                () -> new OilField(1000, 0, 7, 100, Set.of("bad id")));
    }
}
