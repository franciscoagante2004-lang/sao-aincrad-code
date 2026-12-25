package com.aincrad.ui.client;

import com.aincrad.ui.SaoUiFabricMod;
import com.aincrad.ui.entity.IllfangBossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Renders Illfang the Kobold Lord using the 45-cuboid articulated mesh & pixel-art atlas (Fabric 1.21.4).
 */
public class IllfangBossRenderer extends EntityRenderer<IllfangBossEntity, IllfangBossRenderer.State> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "textures/entity/illfang_boss.png");

    public static class State extends LivingEntityRenderState {
        public float attackAnim;
        public boolean hurtFlash;
    }

    public IllfangBossRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.85F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(IllfangBossEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.bodyRot = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        state.yRot = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot) - state.bodyRot;
        state.xRot = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        state.walkAnimationPos = entity.walkAnimation.position(partialTick);
        state.walkAnimationSpeed = entity.walkAnimation.speed(partialTick);
        state.attackAnim = entity.getAttackAnim(partialTick);
        state.ageInTicks = entity.tickCount + partialTick;
        state.hurtFlash = entity.hurtTime > 0 || entity.deathTime > 0;
    }

    @Override
    public void render(State state, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(state, poseStack, buffer, packedLight);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.bodyRot));

        float walkPos = state.walkAnimationPos;
        float walkSpeed = state.walkAnimationSpeed;
        float swing = state.attackAnim;

        float legRotX = Mth.cos(walkPos * 0.6662F) * 0.55F * walkSpeed;
        float armRotX = Mth.cos(walkPos * 0.6662F + (float) Math.PI) * 0.45F * walkSpeed;
        float axeSwingX = swing > 0.0F ? -Mth.sin(swing * (float) Math.PI) * 1.45F : 0.0F;
        float breathY = Mth.sin(state.ageInTicks * 0.08F) * 0.015F;

        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(state.hurtFlash));
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));

        poseStack.pushPose();
        poseStack.translate(0.0F, breathY, 0.0F);
        renderQuads(poseStack, vc, IllfangBossMeshData.BODY, packedLight, overlay);

        renderPart(poseStack, vc, IllfangBossMeshData.HEAD, IllfangBossMeshData.PIVOT_HEAD,
                state.xRot * Mth.DEG_TO_RAD, -state.yRot * Mth.DEG_TO_RAD, 0.0F, packedLight, overlay);

        renderPart(poseStack, vc, IllfangBossMeshData.RIGHT_ARM, IllfangBossMeshData.PIVOT_RIGHT_ARM,
                armRotX + axeSwingX, 0.0F, 0.0F, packedLight, overlay);

        renderPart(poseStack, vc, IllfangBossMeshData.LEFT_ARM, IllfangBossMeshData.PIVOT_LEFT_ARM,
                -armRotX * 0.7F, 0.0F, 0.0F, packedLight, overlay);
        poseStack.popPose();

        renderPart(poseStack, vc, IllfangBossMeshData.RIGHT_LEG, IllfangBossMeshData.PIVOT_RIGHT_LEG,
                -legRotX, 0.0F, 0.0F, packedLight, overlay);

        renderPart(poseStack, vc, IllfangBossMeshData.LEFT_LEG, IllfangBossMeshData.PIVOT_LEFT_LEG,
                legRotX, 0.0F, 0.0F, packedLight, overlay);

        poseStack.popPose();
    }

    private static void renderPart(PoseStack poseStack, VertexConsumer vc,
                                   IllfangBossMeshData.Quad[] quads, float[] pivot,
                                   float rotX, float rotY, float rotZ,
                                   int light, int overlay) {
        poseStack.pushPose();
        poseStack.translate(pivot[0], pivot[1], pivot[2]);
        if (rotY != 0.0F) poseStack.mulPose(Axis.YP.rotation(rotY));
        if (rotX != 0.0F) poseStack.mulPose(Axis.XP.rotation(rotX));
        if (rotZ != 0.0F) poseStack.mulPose(Axis.ZP.rotation(rotZ));
        renderQuads(poseStack, vc, quads, light, overlay);
        poseStack.popPose();
    }

    private static void renderQuads(PoseStack poseStack, VertexConsumer vc,
                                    IllfangBossMeshData.Quad[] quads, int light, int overlay) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        for (IllfangBossMeshData.Quad q : quads) {
            putVert(vc, pose, mat, q.v0(), q.nx(), q.ny(), q.nz(), light, overlay);
            putVert(vc, pose, mat, q.v1(), q.nx(), q.ny(), q.nz(), light, overlay);
            putVert(vc, pose, mat, q.v2(), q.nx(), q.ny(), q.nz(), light, overlay);
            putVert(vc, pose, mat, q.v3(), q.nx(), q.ny(), q.nz(), light, overlay);
        }
    }

    private static void putVert(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                float[] v, float nx, float ny, float nz, int light, int overlay) {
        vc.addVertex(mat, v[0], v[1], v[2])
                .setColor(255, 255, 255, 255)
                .setUv(v[3], v[4])
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
