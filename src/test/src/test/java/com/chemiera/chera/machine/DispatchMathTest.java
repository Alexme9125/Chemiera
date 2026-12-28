package com.chemiera.chera.machine;

import static org.junit.jupiter.api.Assertions.*;

import com.chemiera.chera.api.ChemieraApi;
import com.chemiera.chera.data.Catalog;
import com.chemiera.chera.machine.DispatchMath.Lot;
import com.chemiera.chera.machine.DispatchMath.Route;
import java.util.List;
import org.junit.jupiter.api.Test;

class DispatchMathTest {
    private static final Route QUICK = new Route("quick", 600, 120, 1000, 11520);
    private static final Route RECOVER = new Route("recovery", 800, 200, 1000, 19200);

    @Test
    void aReceiptCreditsUnpolledDeliveriesOnce() {
        assertEquals(0, DispatchMath.outstanding(500, 0, 500, 0));
        assertEquals(500, DispatchMath.outstanding(500, 500, 500, 0));
        assertEquals(200, DispatchMath.outstanding(500, 200, 500, 0));
        int open = DispatchMath.outstanding(1000, 0, 0, 700);
        assertEquals(300, open);
        open = DispatchMath.outstanding(open, 700, 500, 200);
        assertEquals(300, open);
        assertEquals(0, DispatchMath.outstanding(open, 200, 0, 500));
    }

    @Test
    void arbitraryExtensionKeysDoNotSkipTheDrawingOrHandSolderGate() {
        for (String machine :
                List.of("electronic_workbench", "soldering_machine", "smart_assembler")) {
            var process = Catalog.builtin(machine + "_redstone");
            assertNotNull(process);
            assertDoesNotThrow(() -> ChemieraApi.validate(process));
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            ChemieraApi.validate(
                                    ChemieraApi.withId(process, "test:unknown_circuit")));
        }
        for (String type : Fabrication.CHIPS)
            assertDoesNotThrow(() -> ChemieraApi.validate(Catalog.builtin("prototype_" + type)));
    }

    @Test
    void exactSyngasShortfallAndWhitelistedAlternatives() {
        for (int policy = 0; policy < 3; policy++)
            assertEquals(
                    List.of(new Lot("quick", 2), new Lot("recovery", 1)),
                    DispatchMath.plan(List.of(QUICK, RECOVER), 2000, policy));
        assertEquals(List.of(new Lot("quick", 4)), DispatchMath.plan(List.of(QUICK), 2000, 1));
        assertEquals(List.of(new Lot("recovery", 3)), DispatchMath.plan(List.of(RECOVER), 2000, 0));
        assertEquals(List.of(), DispatchMath.plan(List.of(), 2000, 1));
    }

    @Test
    void rankingAndLimits() {
        var routes =
                List.of(
                        new Route("fast", 1, 1, 3, 120),
                        new Route("lean", 1, 4, 1, 80),
                        new Route("eco", 1, 5, 2, 10));
        for (int i = 0; i < routes.size(); i++)
            assertEquals(
                    List.of(new Lot(routes.get(i).id(), 17)), DispatchMath.plan(routes, 17, i));
        assertThrows(IllegalArgumentException.class, () -> DispatchMath.plan(routes, 8001, 0));
    }

    @Test
    void branchReservationsDoNotExceedBudgetAndRecoverLocalPriority() {
        int[] priority = {2, 0, 3, 1}, caps = {1024, 512, 1024, 128}, budget = new int[4];
        DispatchMath.allocate(800, priority, caps, -1, budget);
        assertArrayEquals(new int[] {160, 512, 0, 128}, budget);
        DispatchMath.allocate(800, priority, caps, 2, budget);
        assertArrayEquals(new int[] {0, 0, 800, 0}, budget);
        DispatchMath.allocate(800, priority, caps, -1, budget);
        assertArrayEquals(new int[] {160, 512, 0, 128}, budget);
        DispatchMath.allocate(0, priority, caps, -1, budget);
        assertArrayEquals(new int[4], budget);
    }
}
