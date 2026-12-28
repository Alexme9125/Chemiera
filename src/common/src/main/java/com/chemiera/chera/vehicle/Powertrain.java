package com.chemiera.chera.vehicle;

/**
 * Integral fuel ledger. The engine draws one mB at a time from the tank into a small flywheel. Its
 * sub-mB remainder is carried into the next action, never rounded up per tick.
 */
final class Powertrain {
    static final int CELL = 4_000_000, TANK = 16_000;

    enum Fuel {
        DIESEL("diesel", 192),
        SYNTHETIC("synthetic_diesel", 168),
        BIO("biodiesel", 144),
        REFINED("premium_fuel", 256);
        final String name;
        final int value;

        Fuel(String name, int value) {
            this.name = name;
            this.value = value;
        }
    }

    private boolean electric;
    private Fuel grade = Fuel.DIESEL;
    private int amount, buffer;

    boolean electric() {
        return electric;
    }

    Fuel fuel() {
        return grade;
    }

    int remaining() {
        return amount;
    }

    boolean premium() {
        return !electric && grade == Fuel.REFINED && amount > 0;
    }

    int residual() {
        return buffer;
    }

    int chargeRoom() {
        return electric ? CELL - amount : 0;
    }

    void restore(boolean electric, int fuelIndex, int level, int fraction) {
        this.electric = electric;
        grade =
                fuelIndex >= 0 && fuelIndex < Fuel.values().length
                        ? Fuel.values()[fuelIndex]
                        : Fuel.DIESEL;
        amount = Math.min(electric ? CELL : TANK, Math.max(0, level));
        buffer = electric ? 0 : Math.max(0, Math.min(255, fraction));
    }

    boolean refuel(Fuel fuel, int mb) {
        if (electric || mb <= 0 || mb > TANK - amount || (amount > 0 && fuel != grade))
            return false;
        grade = fuel;
        amount += mb;
        return true;
    }

    boolean recover(int mb) {
        if (electric || mb <= 0 || amount < mb) return false;
        amount -= mb;
        return true;
    }

    boolean convert() {
        if (amount > 0 || electric) return false;
        electric = true;
        amount = buffer;
        buffer = 0;
        return true;
    }

    void charge(long accepted) {
        if (accepted < 0 || accepted > chargeRoom())
            throw new IllegalArgumentException("Invalid FE transfer");
        amount += (int) accepted;
    }

    boolean enough(int cost) {
        return cost >= 0 && (electric ? amount : amount * grade.value + buffer) >= cost;
    }

    void spend(int cost) {
        if (!enough(cost)) throw new IllegalArgumentException("Insufficient drive reserve");
        if (electric) amount -= cost;
        else {
            int charge = Math.max(0, (cost - buffer + grade.value - 1) / grade.value);
            amount -= charge;
            buffer += charge * grade.value - cost;
        }
    }
}
