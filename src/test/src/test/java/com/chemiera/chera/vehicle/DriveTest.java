package com.chemiera.chera.vehicle;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

final class DriveTest {
    @Test
    void controlExpiresOnDriverChangeSilenceOrRelease() {
        var keys = new Driver();
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        keys.accept(first, 10, Driver.FORWARD | Driver.ASSIST | 0x4000);
        keys.accept(first, 10, Driver.FORWARD | Driver.WORK);
        assertEquals(Driver.FORWARD | Driver.WORK | Driver.ASSIST, keys.poll(first, 11));
        assertEquals(Driver.FORWARD | Driver.WORK, keys.poll(first, 12));
        keys.brake();
        keys.accept(first, 13, Driver.WORK);
        assertEquals(0, keys.poll(first, 13));
        keys.accept(first, 14, 0);
        keys.accept(first, 15, Driver.WORK);
        assertEquals(Driver.WORK, keys.poll(first, 17));
        assertEquals(0, keys.poll(first, 23));
        keys.accept(first, 24, Driver.WORK);
        assertEquals(0, keys.poll(second, 25));
        assertEquals(0, keys.poll(first, 26));
        keys.accept(first, 27, Driver.FORWARD);
        keys.clear();
        assertEquals(0, keys.poll(first, 27));
    }

    @Test
    void residualEnergySurvivesRefuelingSavingAndConversion() {
        for (var grade : Powertrain.Fuel.values()) {
            var motor = new Powertrain();
            assertTrue(motor.refuel(grade, 1000));
            assertFalse(motor.refuel(grade, Powertrain.TANK - 999));
            assertFalse(motor.convert());
            int cost = 0;
            for (int i = 0; i < 63; ++i) {
                int fe = i % 3 == 0 ? Plant.BORER.workCost : 36;
                cost += fe;
                motor.spend(fe);
                assertEquals(
                        grade.value * 1000 - cost,
                        grade.value * motor.remaining() + motor.residual());
            }
            var restored = new Powertrain();
            restored.restore(false, grade.ordinal(), motor.remaining(), motor.residual());
            assertFalse(restored.recover(motor.remaining() + 1));
            assertTrue(restored.recover(motor.remaining()));
            assertTrue(restored.convert());
            assertEquals(motor.residual(), restored.remaining());
            assertFalse(restored.convert());
            assertFalse(restored.refuel(grade, 1));
            assertThrows(
                    IllegalArgumentException.class,
                    () -> restored.charge(restored.chargeRoom() + 1));
            restored.charge(restored.chargeRoom());
            restored.spend(Powertrain.CELL);
            assertFalse(restored.enough(1));
            assertThrows(IllegalArgumentException.class, () -> restored.spend(1));
        }
    }

    @Test
    void tankCannotBlendOrMintFuel() {
        var motor = new Powertrain();
        assertTrue(motor.refuel(Powertrain.Fuel.BIO, 1));
        assertFalse(motor.refuel(Powertrain.Fuel.REFINED, 1));
        motor.spend(1);
        assertFalse(motor.recover(1));
        assertTrue(motor.refuel(Powertrain.Fuel.DIESEL, 1));
        motor.spend(Powertrain.Fuel.DIESEL.value + Powertrain.Fuel.BIO.value - 1);
        assertFalse(motor.enough(1));
        assertEquals(0, motor.remaining());
        assertEquals(0, motor.residual());
    }
}
