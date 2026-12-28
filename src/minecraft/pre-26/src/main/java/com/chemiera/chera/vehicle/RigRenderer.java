package com.chemiera.chera.vehicle;

import com.chemiera.chera.Chemiera;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class RigRenderer extends EntityRenderer<RigEntity> {
    private static final ResourceLocation SKIN = Chemiera.id("textures/entity/earthworks.png");
    private final ModelPart root;

    RigRenderer(EntityRendererProvider.Context ctx, Plant plant) {
        super(ctx);
        root = PlantGeometry.bake(plant);
        shadowRadius = plant.width * .68f;
    }

    @Override
    public ResourceLocation getTextureLocation(RigEntity entity) {
        return SKIN;
    }

    @Override
    public void render(
            RigEntity entity,
            float yaw,
            float fraction,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        var pose = entity.pose(fraction);
        PlantGeometry.animate(root, pose);
        stack.pushPose();
        RigAxis.rotate(stack, -pose.heading());
        stack.scale(-1, -1, 1);
        root.render(
                stack,
                buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)),
                light,
                OverlayTexture.NO_OVERLAY);
        stack.popPose();
        super.render(entity, yaw, fraction, stack, buffers, light);
    }
}
