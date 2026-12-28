package com.chemiera.chera.vehicle;

/** Construction vehicles: geometry in blocks and working cost in FE equivalents. */
public enum Plant {
    BORER("tunnel_borer", 2.68f, 2.55f, 0.070, 1800, 3),
    DOZER("bulldozer", 1.94f, 2.18f, 0.126, 700, 2),
    DIGGER("excavator", 1.94f, 2.18f, 0.105, 1050, 8),
    ROLLER("road_roller", 1.86f, 2.1f, 0.161, 500, 2);

    final String path;
    final float width, height;
    final double maxSpeed;
    final int workCost, interval;

    Plant(String path, float width, float height, double maxSpeed, int workCost, int interval) {
        this.path = path;
        this.width = width;
        this.height = height;
        this.maxSpeed = maxSpeed;
        this.workCost = workCost;
        this.interval = interval;
    }

    /** Qualified key used by the gameplay rules and the entity registry. */
    public String id() {
        return "chera:" + path;
    }

    /** Original travel speed in blocks per tick. */
    public double speed() {
        return maxSpeed;
    }

    /** Original FE-equivalent work cost of a single successful action. */
    public int workFe() {
        return workCost;
    }

    /** Original recovery time between successful actions in ticks. */
    public int workInterval() {
        return interval;
    }

    static Plant identify(String id) {
        for (Plant plant : values()) if (plant.path.equals(id)) return plant;
        throw new IllegalArgumentException("Unknown machine " + id);
    }
}
