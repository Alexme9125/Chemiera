package com.chemiera.chera.vehicle;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Articulated industrial equipment. Local +Z is the digging direction, 16 units per block. */
final class PlantGeometry {
    private static final int PAINT = 0,
            FRAME = 1,
            TIRE = 2,
            GLASS = 3,
            STEEL = 4,
            STRIPE = 5,
            LAMP = 6,
            COPPER = 7,
            POWER = 8,
            GRILLE = 9,
            TRIM = 10,
            RED = 11,
            ROD = 12,
            DRUM = 13,
            TEAL = 14,
            PLATE = 15;
    private static final float TAU = (float) (Math.PI * 2);
    private static final int LINKS = 24;

    private PlantGeometry() {}

    private static PartDefinition pivot(
            PartDefinition parent, String id, float x, float y, float z) {
        return parent.addOrReplaceChild(id, CubeListBuilder.create(), PartPose.offset(x, y, z));
    }

    private static void box(
            PartDefinition parent,
            String id,
            int surface,
            float x,
            float y,
            float z,
            float w,
            float h,
            float d) {
        box(parent, id, surface, x, y, z, w, h, d, 0, 0, 0);
    }

    private static void box(
            PartDefinition parent,
            String id,
            int surface,
            float x,
            float y,
            float z,
            float w,
            float h,
            float d,
            float pitch,
            float yaw,
            float roll) {
        int u = Math.floorMod(id.hashCode(), 64);
        parent.addOrReplaceChild(
                id,
                CubeListBuilder.create()
                        .texOffs(u, 64 * surface)
                        .addBox(-w * .5f, -h * .5f, -d * .5f, w, h, d),
                PartPose.offsetAndRotation(x, y, z, pitch, yaw, roll));
    }

    static ModelPart bake(Plant kind) {
        var mesh = new MeshDefinition();
        var base = mesh.getRoot();
        var hull = pivot(base, "hull", 0, 0, 0);
        if (kind == Plant.ROLLER) rollers(base, hull);
        else tracks(base);
        box(hull, "keel", FRAME, 0, -9, 0, 19, 6, 26);
        box(hull, "deck", kind == Plant.BORER ? TEAL : PAINT, 0, -13, 0, 29, 3, 33);
        box(hull, "lip", FRAME, 0, -11.6f, 0, 30, 1, 34);
        var cab = pivot(hull, "cab", 0, 0, 0);
        cabin(cab, kind);
        switch (kind) {
            case DIGGER -> digger(cab);
            case DOZER -> dozer(hull);
            case BORER -> borer(hull);
            case ROLLER -> {
                box(hull, "shaker", GRILLE, 0, -15, 11, 17, 3, 6);
                box(hull, "bevel", STRIPE, 0, -13.1f, 16.7f, 27, 2, 1);
            }
        }
        return LayerDefinition.create(mesh, 256, 1024).bakeRoot();
    }

    private static void cabin(PartDefinition cab, Plant type) {
        int yellow = type == Plant.BORER ? TEAL : PAINT;
        box(cab, "swivel", STEEL, 0, -15, 0, 20, 2, 22);
        box(cab, "cushion", TIRE, 0, -18.3f, 0, 11, 3, 10);
        box(cab, "seat", TIRE, 0, -23, -5, 11, 11, 2, -.08f, 0, 0);
        box(cab, "console", FRAME, 0, -21.5f, 8.1f, 14, 6, 4, .14f, 0, 0);
        box(cab, "dashboard", POWER, 0, -24.4f, 7.1f, 8, .6f, 2.4f, .4f, 0, 0);
        for (int s : new int[] {-1, 1}) {
            box(cab, "lever" + s, ROD, 6 * s, -21, 3.5f, .7f, 7, .7f, -.26f, 0, 0);
            box(cab, "grip" + s, RED, 6 * s, -24, 4.3f, 1.6f, 2, 1.6f);
            box(cab, "sill" + s, yellow, 8 * s, -18, 0, 3, 5, 17);
            box(cab, "rearPost" + s, FRAME, 8 * s, -30, -7.5f, 1.7f, 24, 1.8f);
            box(cab, "post" + s, FRAME, 8 * s, -30, 8, 1.5f, 24, 1.5f, -.065f, 0, 0);
            box(cab, "glass" + s, GLASS, 8 * s, -24, -.6f, .7f, 7, 13.9f);
            box(cab, "headlight" + s, LAMP, 7 * s, -41, 10.5f, 4, 2, 1.5f);
            box(cab, "rearLight" + s, RED, 10 * s, -18, -17.5f, 4, 2, 1);
            box(cab, "bumper" + s, FRAME, 12 * s, -9, -15, 4, 4, 4);
            box(cab, "handRail" + s, TRIM, 13 * s, -21, -10, 1, 6, 1);
            box(cab, "railCap" + s, TRIM, 13 * s, -24, -6, 1, 1, 9);
            box(cab, "railEnd" + s, TRIM, 13 * s, -21, -2, 1, 6, 1);
        }
        box(cab, "rearWindow", GLASS, 0, -28.5f, -7.6f, 14, 12, 1);
        box(cab, "roof", yellow, 0, -43, 0, 20, 2, 21);
        box(cab, "roofTrim", FRAME, 0, -41.5f, 0, 21, 1, 20);
        box(cab, "beaconBase", FRAME, -6, -44.5f, -5, 3, 1, 3);
        box(cab, "beacon", COPPER, -6, -46, -5, 2.3f, 2.8f, 2.3f);
        box(cab, "counterWeight", yellow, 0, -19, -12.8f, 26, 9, 9);
        box(cab, "intake", GRILLE, 0, -19.3f, -17.4f, 13, 5, 1);
        box(cab, "rearStripe", STRIPE, 0, -15.4f, -17.5f, 25, 2, 1);
        var engine = pivot(cab, "fuel", 0, 0, 0);
        box(engine, "stack", FRAME, 10, -32, -12, 2, 17, 2);
        box(engine, "pipe", TIRE, 10, -40, -13, 2, 2, 4, .14f, 0, 0);
        box(engine, "manifold", COPPER, 9.8f, -28, -12, 3, 5, 3);
        var power = pivot(cab, "battery", 0, 0, 0);
        box(power, "pack", FRAME, 0, -25, -12, 22, 4, 7);
        for (int i = -3; i <= 3; i++)
            box(power, "fins" + i, POWER, i * 3, -25.4f, -15.6f, 2.2f, 2.6f, .5f);
    }

    private static void tracks(PartDefinition root) {
        for (int s : new int[] {-1, 1}) {
            var tread = pivot(root, "track" + s, s * 11, -5.2f, 0);
            box(tread, "shoe", TIRE, 0, 0, 0, 6.4f, 8.1f, 24);
            for (int k = -2; k <= 2; k++) {
                var wheel = pivot(tread, "roller" + k, 0, 0, k * 5.3f);
                float d = Math.abs(k) == 2 ? 6.4f : 4.8f;
                box(wheel, "hub", STEEL, 0, 0, 0, 6.9f, d, d);
                box(wheel, "axle", FRAME, 0, 0, 0, 7.1f, d * .72f, d * .72f, TAU / 8, 0, 0);
                box(wheel, "bolt", PAINT, 0, 0, 0, 7.4f, 2, 2);
            }
            for (int n = 0; n < LINKS; n++)
                box(tread, "link" + n, PLATE, 0, 0, 0, 7.8f, 1.5f, 2.95f);
        }
    }

    private static void rollers(PartDefinition root, PartDefinition hull) {
        var drum = pivot(root, "drum", 0, -8.3f, 22);
        for (int i = 0; i < 16; i++) {
            float a = TAU * i / 16;
            box(
                    drum,
                    "shell" + i,
                    DRUM,
                    0,
                    (float) Math.cos(a) * 7.5f,
                    (float) Math.sin(a) * 7.5f,
                    32,
                    1.6f,
                    3.24f,
                    a,
                    0,
                    0);
        }
        box(drum, "core", FRAME, 0, 0, 0, 32.6f, 12, 12);
        box(drum, "inner", PLATE, 0, 0, 0, 32.8f, 10, 10, TAU / 8, 0, 0);
        box(drum, "pin", PAINT, 0, 0, 0, 34, 6, 6);
        for (int s : new int[] {-1, 1}) {
            var rear = pivot(root, "rear" + s, s * 11, -6, -11);
            box(rear, "wheel", TIRE, 0, 0, 0, 8, 11, 11);
            box(rear, "wheel2", TIRE, 0, 0, 0, 8, 10, 10, TAU / 8, 0, 0);
            box(rear, "pin", STEEL, 0, 0, 0, 9, 7, 7);
            box(rear, "cap", PAINT, 0, 0, 0, 10, 4, 4);
            box(hull, "fork" + s, PAINT, s * 17.5f, -10.7f, 17.5f, 2, 4, 16, -.33f, 0, 0);
            box(hull, "forkCap" + s, FRAME, s * 18.5f, -8.6f, 22, 1.5f, 3, 3);
        }
        box(hull, "mudGuard", PAINT, 0, -18.5f, 21, 35, 2.5f, 9);
        box(hull, "frontStripe", STRIPE, 0, -18.5f, 25.8f, 35, 2.5f, 1);
    }

    private static void dozer(PartDefinition hull) {
        var shovel = pivot(hull, "plough", 0, 0, 0);
        box(shovel, "face", PAINT, 0, -8, 24, 44, 12, 3, -.12f, 0, 0);
        box(shovel, "cuttingEdge", STEEL, 0, -1.7f, 25.6f, 45, 3, 3, .19f, 0, 0);
        box(shovel, "visor", STRIPE, 0, -14.5f, 24.7f, 45, 2.5f, 3, .29f, 0, 0);
        for (int s : new int[] {-1, 1}) {
            box(shovel, "side" + s, PAINT, s * 21, -8.5f, 26, 2, 14, 6);
            box(shovel, "arm" + s, FRAME, s * 12, -9, 15, 3, 3, 16, .16f, 0, 0);
            box(shovel, "jack" + s, ROD, s * 9, -12, 15, 1.5f, 2, 15, -.33f, 0, 0);
            box(shovel, "ram" + s, TIRE, s * 9, -13, 12, 2.3f, 2.7f, 9, -.33f, 0, 0);
            box(shovel, "bolt" + s, RED, s * 14, -3, 27.2f, 5, 1.6f, .6f);
        }
        for (int n = -4; n <= 4; n++)
            box(shovel, "tooth" + n, PLATE, 5 * n, -.8f, 27.4f, 2.9f, 1.8f, 4, .08f, 0, 0);
    }

    private static void digger(PartDefinition cab) {
        var boom = pivot(cab, "boom", 10, -18, 6);
        box(boom, "long", PAINT, 0, 0, 18, 4, 5, 36);
        box(boom, "ram", FRAME, 0, -3.8f, 11, 2.7f, 2.5f, 22);
        box(boom, "rod", ROD, 0, -3.8f, 27, 1.4f, 1.4f, 14);
        box(boom, "pipe", TIRE, 2.1f, 2, 18, .7f, .8f, 34);
        box(boom, "cap", FRAME, 0, 0, 35, 5.2f, 5.1f, 5);
        box(boom, "pin", STEEL, 0, 0, 35, 6.2f, 3, 3);
        var stick = pivot(boom, "stick", 0, 0, 35);
        box(stick, "member", PAINT, 0, 0, 17, 3.3f, 4.1f, 35);
        box(stick, "cylinder", FRAME, 0, -2.9f, 11, 2.3f, 2.3f, 19);
        box(stick, "chrome", ROD, 0, -2.9f, 25, 1.5f, 1.5f, 11);
        box(stick, "gusset", STRIPE, 0, 0, 26, 3.6f, 4.4f, 4);
        box(stick, "knuckle", FRAME, 0, 0, 34, 5, 4, 4);
        var scoop = pivot(stick, "bucket", 0, 0, 34);
        box(scoop, "back", STEEL, 0, 3, 1, 12, 9, 2, .15f, 0, 0);
        box(scoop, "base", PLATE, 0, 7, -3, 13, 2, 10);
        for (int s : new int[] {-1, 1})
            box(scoop, "cheek" + s, STEEL, s * 5.8f, 3.8f, -2, 1.5f, 7, 8);
        for (int i = -2; i <= 2; i++)
            box(scoop, "fang" + i, ROD, 2.5f * i, 7, -9.5f, 1.5f, 1.7f, 4, -.1f, 0, 0);
    }

    private static void borer(PartDefinition hull) {
        for (int s : new int[] {-1, 1}) {
            box(hull, "housing" + s, TEAL, 17 * s, -17, -1, 5, 20, 34);
            box(hull, "intake" + s, GRILLE, 20 * s, -17, -4, 1, 11, 13);
            box(hull, "jack" + s, ROD, 15 * s, -24, 15, 4, 4, 17);
            box(hull, "collar" + s, FRAME, 15 * s, -24, 10, 6, 6, 8);
            box(hull, "band" + s, STRIPE, 17 * s, -17, -13, 5.5f, 20.4f, 4);
        }
        var plate = pivot(hull, "head", 0, -22, 24);
        for (int i = 0; i < 16; i++) {
            float a = TAU * i / 16;
            float x = (float) Math.cos(a), y = (float) Math.sin(a);
            box(plate, "rim" + i, STEEL, 20 * x, 20 * y, 1, 4, 8.2f, 6, 0, 0, a);
            box(plate, "bit" + i, TRIM, 20 * x, 20 * y, 5, 3, 3, 3, 0, 0, a);
            if (i % 2 == 0) {
                box(plate, "spoke" + i, TEAL, 11 * x, 11 * y, 0, 17, 5, 5, 0, 0, a);
                box(plate, "tooth" + i, ROD, 12 * x, 12 * y, 3, 6, 2, 3, 0, 0, a + .13f);
            }
        }
        box(plate, "hub", FRAME, 0, 0, 1, 11, 11, 8);
        box(plate, "hub2", FRAME, 0, 0, 1, 10, 10, 8, 0, 0, TAU / 8);
        box(plate, "tip", COPPER, 0, 0, 6, 6, 6, 5);
    }

    private static void extend(ModelPart parent, String name, float z, float factor) {
        var segment = parent.getChild(name);
        segment.z = z * factor;
        segment.zScale = factor;
    }

    static void animate(ModelPart base, VehiclePose pose) {
        var hull = base.getChild("hull");
        var cab = hull.getChild("cab");
        cab.getChild("battery").visible = pose.electric();
        cab.getChild("fuel").visible = !pose.electric();
        float width = (pose.radius() * 2 + 1) / 3f;
        float t = pose.travel() * 16;
        float pulse = pose.engage() ? (float) Math.sin(pose.age() * .5f) : 0;
        hull.y = pose.plant() == Plant.ROLLER ? pulse * .27f : 0;
        if (pose.plant() == Plant.ROLLER) {
            base.getChild("drum").xScale = width;
            base.getChild("drum").xRot = -t / 8.3f;
            for (int s : new int[] {-1, 1}) base.getChild("rear" + s).xRot = -t / 6;
            return;
        }
        for (int s : new int[] {-1, 1}) moveTrack(base.getChild("track" + s), t);
        switch (pose.plant()) {
            case DIGGER -> {
                cab.yRot = (float) Math.toRadians(pose.swivel());
                var boom = cab.getChild("boom");
                var stick = boom.getChild("stick");
                var bucket = stick.getChild("bucket");
                float z = 50 + pose.lift() * 10.4f - (pose.engage() ? 3 * pulse : 0);
                float y = pose.auxiliary() ? 10 : pose.height() + pulse * 2;
                float distance = (float) Math.hypot(y, z);
                float factor = pose.lift() > 2 ? Math.max(1, distance / 68.9f) : 1;
                // Only the telescoping members extend. Hinge pins and the bucket stay rigid.
                extend(boom, "long", 18, factor);
                extend(boom, "ram", 11, factor);
                extend(boom, "rod", 27, factor);
                extend(boom, "pipe", 18, factor);
                stick.z = boom.getChild("cap").z = boom.getChild("pin").z = 35 * factor;
                extend(stick, "member", 17, factor);
                extend(stick, "cylinder", 11, factor);
                extend(stick, "chrome", 25, factor);
                stick.getChild("gusset").z = 26 * factor;
                bucket.z = stick.getChild("knuckle").z = 34 * factor;
                float radius = Math.max(9, Math.min(68.9f, distance / factor));
                float bend =
                        (float) Math.acos((radius * radius - 35 * 35 - 34 * 34) / (2 * 35 * 34));
                boom.xRot =
                        (float) Math.atan2(y, z)
                                + (float) Math.atan2(34 * Math.sin(bend), 35 + 34 * Math.cos(bend));
                stick.xRot = -bend;
                bucket.xRot =
                        -boom.xRot - stick.xRot + (pose.auxiliary() ? -.85f : .28f) + pulse * .28f;
            }
            case DOZER -> {
                var blade = hull.getChild("plough");
                blade.y = (pose.engage() ? -.25f : -3.1f) - pose.lift() * 4.75f;
                blade.getChild("face").xScale =
                        blade.getChild("visor").xScale =
                                blade.getChild("cuttingEdge").xScale = width;
                for (int side = -1; side <= 1; side += 2) {
                    blade.getChild("side" + side).x = 21 * side * width;
                    blade.getChild("bolt" + side).x = 14 * side * width;
                }
                for (int n = -4; n <= 4; n++) blade.getChild("tooth" + n).x = 5 * n * width;
            }
            case BORER -> {
                var head = hull.getChild("head");
                head.xScale = head.yScale = width;
                head.y = -22 - (pose.radius() - 1) * 16;
                head.zRot = (pose.strokes() + pose.travel() * 4) * .34f;
                head.z = 24 + pulse * 1.5f;
            }
            default -> {}
        }
    }

    private static void moveTrack(ModelPart track, float t) {
        float radius = 4.48f;
        float arc = (float) Math.PI * radius;
        float loop = 44 + 2 * arc;
        for (int w = -2; w <= 2; w++) track.getChild("roller" + w).xRot = -t / 3;
        for (int i = 0; i < LINKS; i++) {
            var link = track.getChild("link" + i);
            float at = ((i * loop / LINKS + t) % loop + loop) % loop;
            if (at < 22) {
                link.y = -radius;
                link.z = at - 11;
                link.xRot = 0;
            } else if (at < 22 + arc) {
                float a = (at - 22) / radius;
                link.y = -radius * (float) Math.cos(a);
                link.z = 11 + radius * (float) Math.sin(a);
                link.xRot = -a;
            } else if (at < 44 + arc) {
                link.y = radius;
                link.z = 33 + arc - at;
                link.xRot = 0;
            } else {
                float a = (at - 44 - arc) / radius;
                link.y = radius * (float) Math.cos(a);
                link.z = -11 - radius * (float) Math.sin(a);
                link.xRot = -a;
            }
        }
    }
}
