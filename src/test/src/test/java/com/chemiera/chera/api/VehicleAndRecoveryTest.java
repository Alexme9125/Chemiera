package com.chemiera.chera.api;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.data.OilField;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class VehicleAndRecoveryTest {
    private static final String DOZER = "chera:bulldozer", EXCAVATOR = "chera:excavator";
    private static final String EXTERNAL = "addon:reserve/foam";

    @Test
    void unmodifiedVehiclesKeepTheirOriginalSettings() {
        var stock = Gameplay.decode(Map.of()).vehicles();
        assertEquals(4, stock.size());
        record Setting(String id, double speed, int cost, int ticks) {}
        for (var expected :
                List.of(
                        new Setting("chera:tunnel_borer", .070, 1800, 3),
                        new Setting(DOZER, .126, 700, 2),
                        new Setting(EXCAVATOR, .105, 1050, 8),
                        new Setting("chera:road_roller", .161, 500, 2))) {
            var rule = stock.get(expected.id());
            assertEquals(expected.speed(), rule.speed());
            assertEquals(expected.cost(), rule.workFe());
            assertEquals(expected.ticks(), rule.interval());
            assertTrue(rule.assist() && rule.auxiliary());
            for (boolean electric : List.of(false, true)) {
                assertTrue(rule.powered(electric));
                assertEquals(36, rule.cost(rule.moveFe(), electric));
                assertEquals(24, rule.cost(rule.turnFe(), electric));
                assertEquals(expected.cost(), rule.cost(rule.workFe(), electric));
            }
        }
        assertEquals(3.5, stock.get(EXCAVATOR).armLength(0));
    }

    @Test
    void vehicleOverridesAreBoundedByAttachmentAndMotor() {
        var state =
                Gameplay.decode(
                        Map.of(
                                "vehicles/" + DOZER,
                                Map.of(
                                        "radius",
                                        "3",
                                        "work_fe",
                                        "451",
                                        "electric_efficiency",
                                        "400",
                                        "fuel_efficiency",
                                        "25",
                                        "auxiliary",
                                        "false",
                                        "combustion",
                                        "false"),
                                "vehicles/" + EXCAVATOR,
                                Map.of("reach", "6.5"),
                                "vehicles/chera:road_roller",
                                Map.of("disabled", "true")));
        var dozer = state.vehicles().get(DOZER);
        assertFalse(dozer.powered(false));
        assertTrue(dozer.powered(true));
        assertFalse(dozer.auxiliary());
        assertEquals(113, dozer.cost(dozer.workFe(), true));
        assertEquals(1804, dozer.cost(dozer.workFe(), false));
        assertEquals(1, dozer.cost(1, true));
        assertEquals(4_000_000, dozer.cost(1_000_000, false));
        assertEquals(3, dozer.radius());
        assertEquals(7.8, state.vehicles().get(EXCAVATOR).armLength(Integer.MAX_VALUE));
        assertFalse(state.vehicles().containsKey("chera:road_roller"));
        for (var bad :
                List.of(
                        Map.of("interval", "0"),
                        Map.of("move_fe", "0"),
                        Map.of("speed", "NaN"),
                        Map.of("speed", "Infinity"),
                        Map.of("reach", "2.9"),
                        Map.of("radius", "4"),
                        Map.of("radius", "1.5"),
                        Map.of("electric", "false", "combustion", "false"),
                        Map.of("allow_protected", "true"),
                        Map.of("fuel_efficiency", "401"))) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> Gameplay.decode(Map.of("vehicles/" + DOZER, bad)));
        }
        assertThrows(
                IllegalArgumentException.class,
                () -> Gameplay.decode(Map.of("vehicles/addon:phantom", Map.of())));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        Gameplay.decode(
                                Map.of("vehicles/chera:tunnel_borer", Map.of("radius", "0"))));
        assertThrows(
                IllegalArgumentException.class,
                () -> Gameplay.decode(Map.of("vehicles/" + EXCAVATOR, Map.of("reach", "6.6"))));
    }

    @Test
    void originalMarkerSurvivesPriorityChangesButNotChangesToUnfinishedWork() {
        var baseline =
                Gameplay.decode(Map.of()).recovery().values().stream()
                        .sorted(RecoveryRule.ORDER)
                        .toList();
        assertEquals(List.of(30, 45, 60), baseline.stream().map(RecoveryRule::percent).toList());
        for (var method : baseline) {
            assertEquals(RecoveryRule.legacyBit(method.id()), method.executionKey());
            assertEquals(128, method.fePerTick());
            assertEquals(300, method.ticks());
            var changed =
                    Gameplay.decode(Map.of("recovery/" + method.id(), Map.of("priority", "400")));
            assertEquals(method.executionKey(), changed.recovery().get(method.id()).executionKey());
            changed =
                    Gameplay.decode(
                            Map.of("recovery/" + method.id(), Map.of("fe_per_tick", "129")));
            assertNotEquals(
                    method.executionKey(), changed.recovery().get(method.id()).executionKey());
        }
        var replacement =
                Gameplay.decode(
                        Map.of(
                                "recovery/chera:water",
                                Map.of("fluid", "", "item", "minecraft:clay_ball", "count", "2")));
        assertEquals(0, replacement.recovery().get("chera:water").amount());
        assertEquals(2, replacement.recovery().get("chera:water").count());
    }

    @Test
    void treatmentRejectsMissingInputsAndImpossibleQuantities() {
        for (Map<String, String> row :
                List.of(
                        Map.<String, String>of(),
                        Map.of("count", "1"),
                        Map.of("item", "minecraft:air"),
                        Map.of("fluid", "minecraft:empty"),
                        Map.of("item", "test:a", "amount", "1000"),
                        Map.of("fluid", "test:x", "count", "1"),
                        Map.of("item", "test:a", "count", "0"),
                        Map.of("item", "test:a", "count", "65"),
                        Map.of("fluid", "test:x", "amount", "8001"),
                        Map.of("item", "test:a", "ticks", "0"),
                        Map.of("item", "test:a", "fe_per_tick", "-1"),
                        Map.of("item", "test:a", "percent", "0"),
                        Map.of("item", "test:a", "percent", "101"),
                        Map.of("item", "test:a", "repeat", "true")))
            assertThrows(
                    IllegalArgumentException.class,
                    () -> Gameplay.decode(Map.of("recovery/" + EXTERNAL, row)));
    }

    @Test
    void javaProviderWithdrawalDoesNotResetSharedHistory() {
        var field = new OilField(1_000_000, 0, 7, 600_000);
        var before = Gameplay.current().definitions();
        try {
            Gameplay.configure(
                    "addon",
                    r -> {
                        r.set(
                                "recovery",
                                "reserve/foam",
                                Map.of(
                                        "item",
                                        "minecraft:clay_ball",
                                        "count",
                                        2,
                                        "fluid",
                                        "minecraft:water",
                                        "amount",
                                        500,
                                        "percent",
                                        25));
                        r.set("vehicles", DOZER, Map.of("radius", 2));
                    });
            var method = Gameplay.current().recovery().get(EXTERNAL);
            assertNotNull(method);
            assertFalse(field.depleted());
            assertEquals(2, Gameplay.current().vehicles().get(DOZER).radius());
            assertTrue(field.reserve(0, 11, method));
            assertFalse(field.recover(1, 25, method));
            assertTrue(field.recover(2, 11, method));
            assertEquals(250_000, field.remaining());
            for (long tick = 20; field.remaining() != 0; tick += 20)
                field.take(tick, Integer.MAX_VALUE);
            Gameplay.configure("addon", r -> r.disable("recovery", EXTERNAL));
            assertTrue(field.depleted());
            Gameplay.configure(
                    "addon",
                    r ->
                            r.set(
                                    "recovery",
                                    EXTERNAL,
                                    Map.of("item", "minecraft:dirt", "percent", 100)));
            assertTrue(field.depleted());
            assertFalse(field.recover(1_000_000, 25, Gameplay.current().recovery().get(EXTERNAL)));
            assertTrue(field.spent(EXTERNAL));
        } finally {
            Gameplay.configure("addon", r -> {});
        }
        assertEquals(before, Gameplay.current().definitions());
    }
}
