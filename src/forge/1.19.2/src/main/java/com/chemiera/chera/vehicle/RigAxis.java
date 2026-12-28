package com.chemiera.chera.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;

final class RigAxis {
    static void rotate(PoseStack stack, float degree) {
        stack.mulPose(Vector3f.YP.rotationDegrees(degree));
    }
}
