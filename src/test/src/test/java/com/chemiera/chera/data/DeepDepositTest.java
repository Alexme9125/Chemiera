package com.chemiera.chera.data;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.api.CatalystRule;
import com.chemiera.chera.data.DeepDeposit.Resource;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class DeepDepositTest {
    @Test
    void aFreshControllerAndItsNeighborsSeeTheSameGeology() {
        assertEquals(DeepDeposit.sector(-128, -128), DeepDeposit.sector(-1, -1));
        assertNotEquals(DeepDeposit.sector(-1, 0), DeepDeposit.sector(0, 0));
        var seen = EnumSet.noneOf(Resource.class);
        for (int x = -15; x <= 15; x++) {
            for (int z = -15; z <= 15; z++) {
                var a = new DeepDeposit(1234, DeepDeposit.sector(x * 128, z * 128));
                var b = new DeepDeposit(1234, DeepDeposit.sector(x * 128 + 127, z * 128 + 127));
                assertEquals(a.resource, b.resource);
                assertEquals(a.initial, b.initial);
                assertTrue(a.initial >= 96 && a.initial <= 192);
                seen.add(a.resource);
            }
        }
        assertEquals(EnumSet.allOf(Resource.class), seen);
    }

    @Test
    void limitSurvivesDepletionAndReopening() {
        var a = new DeepDeposit(1, 9);
        for (int i = 0; i < a.initial; ++i) assertTrue(a.extract(10));
        assertEquals(0, a.remaining());
        assertFalse(a.extract(11));
        var b = new DeepDeposit(1, 9);
        b.restore(a.remaining(), a.nextPoor());
        assertEquals(b.resource.poor, b.output());
        assertFalse(b.extract(1009));
        assertTrue(b.extract(1010));
        assertFalse(b.extract(1010));
        assertTrue(b.extract(100000));
        assertFalse(b.extract(100001));
    }

    @Test
    void directCoalBurningCoversAnUnboostedCycleAndLoader() {
        int loadedCycle = DeepDeposit.CYCLE * DeepDeposit.POWER + DeepDeposit.POOR_INTERVAL * 32;
        assertTrue(Resource.COAL.poor.quantity() * 16_000 > loadedCycle);
        for (Resource r : Resource.values()) {
            assertFalse(r.poor.id().contains("uranium"));
            if (List.of(Resource.NICKEL, Resource.BAUXITE, Resource.PLATINUM_GROUP).contains(r)) {
                assertTrue(r.poor.pulp());
                assertNotEquals(r.rich.id(), r.poor.id());
                assertTrue(r.poor.id().startsWith("chera:lean_"));
            }
        }
    }

    @Test
    void everyRefiningOrderConsumesItsLiquorExactlyOnce() {
        for (String metal : List.of("platinum", "palladium", "iridium")) {
            var first = Catalog.process("pgm_first_" + metal);
            var liquor = first.fluidsOut().get(0);
            var finish =
                    Catalog.processes().stream()
                            .filter(p -> p.fluidsIn().contains(liquor))
                            .toList();
            assertEquals(1, finish.size());
            var charges = new HashMap<String, Integer>();
            for (var recipe : List.of(first, finish.get(0))) {
                for (var part : recipe.itemsOut())
                    charges.merge(part.id(), part.maximumAmount(), Integer::sum);
            }
            assertEquals(
                    Map.of(
                            "chera:platinum_charge",
                            1,
                            "chera:palladium_charge",
                            1,
                            "chera:iridium_charge",
                            1),
                    charges);
            assertTrue(finish.get(0).fluidsOut().isEmpty());
        }
        assertEquals(512, CatalystRule.find("chera:advanced_platinum_catalyst").batches());
    }

    @Test
    void acceptanceReturnsPhysicalSamplesAndUsesOneLog() {
        for (String name : List.of("trial_balance_1", "trial_balance_2")) {
            var p = Catalog.process(name);
            assertEquals("trial_station", p.machine());
            assertEquals(p.fluidsIn(), p.fluidsOut());
            assertEquals(p.itemsIn().subList(1, 3), p.itemsOut().subList(1, 3));
            assertEquals("chera:trial_log", p.itemsIn().get(0).id());
            assertEquals("chera:plant_blueprint", p.itemsOut().get(0).id());
        }
    }
}
