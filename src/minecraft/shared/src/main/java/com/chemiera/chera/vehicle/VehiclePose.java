package com.chemiera.chera.vehicle;

/** Client-side snapshot read once per rendered frame. */
record VehiclePose(
        Plant plant,
        float heading,
        float swivel,
        float height,
        float lift,
        int radius,
        boolean engage,
        boolean auxiliary,
        boolean electric,
        float travel,
        float strokes,
        float age) {}
