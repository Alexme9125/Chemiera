package com.chemiera.chera.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

final class RigAxis {
    static void rotate(PoseStack stack, float degree) {
        stack.mulPose(Axis.YP.rotationDegrees(degree));
    }
}
