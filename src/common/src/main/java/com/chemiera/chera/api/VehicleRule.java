package com.chemiera.chera.api;

import com.chemiera.chera.vehicle.Plant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Server movement and work settings for one of the four registered vehicles. Fixed tank and battery
 * capacities keep stored fuel and charge independent of rule changes.
 */
public record VehicleRule(
        String id,
        double speed,
        int workFe,
        int moveFe,
        int turnFe,
        int interval,
        int fuelEfficiency,
        int electricEfficiency,
        int radius,
        double reach,
        boolean assist,
        boolean auxiliary,
        boolean combustion,
        boolean electric) {
    /** Bare entries retain the original machine settings. */
    public static Map<String, Map<String, String>> defaults() {
        var result = new LinkedHashMap<String, Map<String, String>>();
        for (var plant : Plant.values()) result.put(plant.id(), Map.of());
        return Map.copyOf(result);
    }

    /** Limits the sweep and the boom independently, rejecting fields for unrelated attachments. */
    public static VehicleRule parse(String id, RuleFields fields) {
        for (var plant : Plant.values()) {
            if (!plant.id().equals(id)) continue;
            var rule =
                    new VehicleRule(
                            id,
                            fields.decimal("speed", plant.speed(), .01, .30),
                            fields.integer("work_fe", plant.workFe(), 1, 1_000_000),
                            fields.integer("move_fe", 36, 1, 1_000_000),
                            fields.integer("turn_fe", 24, 1, 1_000_000),
                            fields.integer("interval", plant.workInterval(), 1, 200),
                            fields.integer("fuel_efficiency", 100, 25, 400),
                            fields.integer("electric_efficiency", 100, 25, 400),
                            plant == Plant.DIGGER
                                    ? 0
                                    : fields.integer("radius", 1, plant == Plant.BORER ? 1 : 0, 3),
                            plant == Plant.DIGGER ? fields.decimal("reach", 3.5, 2.5, 6.5) : 2,
                            fields.bool("assist", true),
                            fields.bool("auxiliary", true),
                            fields.bool("combustion", true),
                            fields.bool("electric", true));
            if (!rule.combustion() && !rule.electric())
                throw new IllegalArgumentException("Use disable to park " + id);
            return rule;
        }
        throw new IllegalArgumentException("Unknown construction vehicle " + id);
    }

    /** Registration determines which motors can be operated, not the kind of the stored engine. */
    public boolean powered(boolean electricMotor) {
        return electricMotor ? electric : combustion;
    }

    /** Rounded up once per paid turn, movement tick or work stroke, never per mB of fuel. */
    public int cost(int base, boolean electricMotor) {
        if (base < 1 || base > 1_000_000) throw new IllegalArgumentException("Invalid drive cost");
        int efficiency = electricMotor ? electricEfficiency : fuelEfficiency;
        return (base * 100 + efficiency - 1) / efficiency;
    }

    /** Mechanical stop for the excavator's five operator-controlled reach positions. */
    public double armLength(int adjustment) {
        return reach + .65 * Math.max(-2, Math.min(2, adjustment));
    }
}
