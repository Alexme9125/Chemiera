package com.chemiera.chera.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.api.Gameplay;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class MachineRuleTest {
    private static final String ID = "assays:lab/wash";

    private static Gameplay.State definition(Map<String, String> fields) {
        return Gameplay.decode(Map.of("machines/" + ID, fields));
    }

    @Test
    void layoutRoundTripKeepsEveryAsymmetricShapeAndOptionalSlot() {
        for (int a = 0; a <= 6; a++)
            for (int b = 0; b <= 4; b++)
                for (int c = 0; c <= 6; c++)
                    for (int d = 0; d <= 4; d++) {
                        if (a + b == 0 || c + d == 0) continue;
                        for (int flags = 0; flags < 8; flags++) {
                            var layout =
                                    new MachineLayout(
                                            a,
                                            b,
                                            c,
                                            d,
                                            (flags & 1) != 0,
                                            (flags & 2) != 0,
                                            (flags & 4) != 0);
                            assertEquals(layout, MachineLayout.unpack(layout.packed()));
                            assertEquals(
                                    layout.expandable() ? Math.min(a, 4) : a,
                                    layout.inputItems(false));
                            assertEquals(
                                    layout.expandable() ? Math.min(d, 2) : d,
                                    layout.outputFluids(false));
                            assertEquals(c, layout.outputItems(true));
                            assertEquals(b, layout.inputFluids(true));
                        }
                    }
        assertThrows(IllegalArgumentException.class, () -> MachineLayout.unpack(0));
        assertThrows(IllegalArgumentException.class, () -> MachineLayout.unpack(32768));
    }

    @Test
    void sixItemInputsDoNotImplyCatalystsOrExpansion() {
        var state = definition(Map.of("input_items", "6", "output_fluids", "4"));
        var rule = state.machines().get(ID);
        assertEquals("chera:catalytic_pool", rule.icon());
        assertEquals("machine.assays.lab.wash", rule.translation());
        assertEquals(ID, rule.name());
        var layout = Gameplay.checking(state, () -> MachineLayout.of(ID));
        assertSame(rule.layout(), layout);
        assertEquals(6, layout.inputItems(false));
        assertEquals(4, layout.outputFluids(false));
        assertFalse(layout.pool() || layout.catalyst() || layout.controls() || layout.expandable());
        assertThrows(IllegalArgumentException.class, () -> MachineLayout.of(ID, Map.of()));
    }

    @Test
    void independentOptionsAndNativeShapesRemainAvailable() {
        var state =
                definition(
                        Map.of(
                                "input_items",
                                "1",
                                "output_items",
                                "5",
                                "input_fluids",
                                "1",
                                "catalyst",
                                "true",
                                "expandable",
                                "true",
                                "icon",
                                "minecraft:spyglass"));
        var layout = MachineLayout.of(ID, state.machines());
        assertTrue(layout.catalyst() && layout.trayUpgrade());
        assertFalse(layout.controls() || layout.tankUpgrade());
        assertEquals(1, layout.inputItems(false));
        assertEquals(1, layout.inputFluids(false));
        assertEquals(4, layout.outputItems(false));
        var pool = MachineLayout.of("catalytic_pool");
        assertTrue(pool.catalyst() && pool.controls() && pool.trayUpgrade() && pool.tankUpgrade());
        assertEquals(4, MachineLayout.of("molten_electrolyzer").outputFluids(false));
    }

    @Test
    void rejectsUnknownFieldsOversizeLanesAndNativeCollisions() {
        for (var row :
                java.util.List.of(
                        Map.of("input_items", "1"),
                        Map.of("output_fluids", "1"),
                        Map.of("input_items", "7", "output_items", "1"),
                        Map.of("input_items", "1", "output_fluids", "5"),
                        Map.of("input_items", "1", "output_items", "2", "catalyst", "1"),
                        Map.of("input_items", "1", "output_items", "1", "typo", "true"),
                        Map.of("input_fluids", "1", "output_fluids", "1", "icon", "minecraft:air")))
            assertThrows(IllegalArgumentException.class, () -> definition(row), row.toString());
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Gameplay.decode(
                                Map.of(
                                        "machines/chera:pyrolyzer",
                                        Map.of("input_items", "1", "output_items", "1"))));
    }
}
