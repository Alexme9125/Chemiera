package com.chemiera.chera.vehicle;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.model.geom.ModelPart;

/** Plain JVM model test, independent of test worlds, game login, and release class paths. */
public final class GeometryCheck {
    private GeometryCheck() {}

    private static List<ModelPart> parts(ModelPart root) {
        Object all = root.getAllParts();
        Stream<?> values = all instanceof Stream<?> stream ? stream : ((List<?>) all).stream();
        return values.map(ModelPart.class::cast).toList();
    }

    private static long fingerprint(List<ModelPart> parts, Plant machine) {
        long result = 0;
        for (var child : parts) {
            float[] transform = {child.x, child.y, child.z, child.xRot, child.yRot, child.zRot};
            for (float value : transform) {
                if (!Float.isFinite(value)) throw new AssertionError("Invalid joint on " + machine);
                result = result * 31 + Float.floatToIntBits(value);
            }
        }
        return result;
    }

    /** Bakes models and exercises all reach settings, reverse travel and both power modes. */
    public static void main(String[] args) throws IOException {
        var report = new StringBuilder();
        for (var machine : Plant.values()) {
            var root = PlantGeometry.bake(machine);
            var parts = parts(root);
            var states = new HashSet<Long>();
            long solids = parts.stream().filter(child -> !child.isEmpty()).count();
            if (solids < 60) throw new AssertionError(machine + " missing parts");
            for (int frame = 0; frame < 480; frame++) {
                var pose =
                        new VehiclePose(
                                machine,
                                frame * .75f,
                                -170 + frame * 340f / 479f,
                                -46 + frame * 80f / 479f,
                                machine == Plant.DIGGER && frame > 400 ? 6.6f : frame % 5 - 2,
                                1 + (frame / 80) % 3,
                                frame % 3 != 0,
                                (frame / 80) % 2 == 0,
                                frame >= 240,
                                (frame - 200) * .025f,
                                frame / 4f,
                                frame * .25f);
                PlantGeometry.animate(root, pose);
                var hull = root.getChild("hull");
                var cab = hull.getChild("cab");
                float width = (pose.radius() * 2 + 1) / 3f;
                if (machine == Plant.DOZER
                                && hull.getChild("plough").getChild("face").xScale != width
                        || machine == Plant.BORER && hull.getChild("head").xScale != width
                        || machine == Plant.ROLLER && root.getChild("drum").xScale != width
                        || machine == Plant.DIGGER
                                && frame > 400
                                && cab.getChild("boom").getChild("stick").z <= 35)
                    throw new AssertionError("Wrong attachment settings on " + machine);
                if (cab.getChild("fuel").visible == pose.electric()
                        || cab.getChild("battery").visible != pose.electric())
                    throw new AssertionError(machine + " incorrect drive display");
                states.add(fingerprint(parts, machine));
            }
            if (states.size() < 450) throw new AssertionError(machine + " stopped animating");
            report.append(machine.path)
                    .append("  solids=")
                    .append(solids)
                    .append("  poses=")
                    .append(states.size())
                    .append('\n');
        }
        Files.writeString(Path.of(args[0]), report);
    }
}
