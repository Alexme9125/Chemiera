package com.chemiera.chera.vehicle;

import com.chemiera.chera.Chemiera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

final class RigRenderer extends EntityRenderer<RigEntity, RigRenderer.State> {
    private static final Identifier SKIN = Chemiera.id("textures/entity/earthworks.png");
    private final Machine model;

    RigRenderer(EntityRendererProvider.Context context, Plant plant) {
        super(context);
        model = new Machine(PlantGeometry.bake(plant));
        shadowRadius = plant.width * .68f;
    }

    static final class State extends EntityRenderState {
        VehiclePose pose;
    }

    private static final class Machine extends EntityModel<State> {
        private final ModelPart geometry;

        Machine(ModelPart geometry) {
            super(geometry, RenderTypes::entityCutout);
            this.geometry = geometry;
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            PlantGeometry.animate(geometry, state.pose);
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RigEntity entity, State state, float amount) {
        super.extractRenderState(entity, state, amount);
        state.pose = entity.pose(amount);
    }

    @Override
    public void submit(
            State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(-state.pose.heading()));
        stack.scale(-1, -1, 1);
        collector.submitModel(
                model,
                state,
                stack,
                RenderTypes.entityCutout(SKIN),
                state.lightCoords,
                OverlayTexture.NO_OVERLAY,
                state.outlineColor,
                null);
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }
}
