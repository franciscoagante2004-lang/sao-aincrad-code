package com.aincrad.ui.client.anim;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Anime SAO Dash VFX for Fabric 1.21.4:
 * Sharp aerodynamic wind streaks ("riscos de vento") streaming along the exact dash vector
 * + translucent stretched motion-blur silhouette ("vulto").
 */
public final class SaoDashVfxRenderer {
    private static final class DashEffect {
        final Vec3 origin;
        final float yaw;
        final int color;
        final long startMs;
        final long durationMs = 340L;

        DashEffect(Vec3 origin, float yaw, int color) {
            this.origin = origin;
            this.yaw = yaw;
            this.color = color;
            this.startMs = System.currentTimeMillis();
        }
    }

    private static final List<DashEffect> ACTIVE = new CopyOnWriteArrayList<>();

    private SaoDashVfxRenderer() {}

    public static void spawnDashWind(Vec3 origin, float yaw, int color) {
        ACTIVE.add(new DashEffect(origin, yaw, color));
    }

    public static void renderWorld(WorldRenderContext context) {
        if (ACTIVE.isEmpty()) return;
        PoseStack poseStack = context.matrixStack();
        Camera camera = context.camera();
        if (poseStack == null || camera == null) return;
        long now = System.currentTimeMillis();
        Vec3 camPos = camera.getPosition();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(CoreShaders.POSITION_COLOR);

        Iterator<DashEffect> it = ACTIVE.iterator();
        while (it.hasNext()) {
            DashEffect e = it.next();
            float p = (now - e.startMs) / (float) e.durationMs;
            if (p >= 1.0F) {
                ACTIVE.remove(e);
                continue;
            }
            float alpha = (1.0F - p) * (1.0F - p * 0.45F);
            float r = ((e.color >> 16) & 0xFF) / 255.0F;
            float g = ((e.color >> 8) & 0xFF) / 255.0F;
            float b = (e.color & 0xFF) / 255.0F;

            poseStack.pushPose();
            poseStack.translate(e.origin.x - camPos.x, e.origin.y - camPos.y, e.origin.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-e.yaw));

            Matrix4f mat = poseStack.last().pose();
            BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

            // 1. Sharp aerodynamic wind streaks ("riscos de vento")
            int streakCount = 14;
            for (int i = 0; i < streakCount; i++) {
                float fi = i / (float) streakCount;
                float angle = fi * Mth.TWO_PI + 0.35F;
                float radius = 0.28F + (i % 3) * 0.26F;
                float sx = Mth.cos(angle) * radius;
                float sy = 0.25F + (i % 5) * 0.34F;
                float zHead = -0.35F + p * 3.4F + (i % 4) * 0.28F;
                float length = 0.85F + (i % 3) * 0.45F;
                float halfW = 0.022F + (i % 2) * 0.012F;
                float sa = alpha * (0.55F + 0.35F * (1.0F - fi));

                addStreak(buf, mat, sx, sy, zHead - length, zHead, halfW, 0.0F, r, g, b, sa);
                addStreak(buf, mat, sx, sy, zHead - length, zHead, 0.0F, halfW, 0.92F, 0.99F, 1.0F, sa * 0.9F);
            }

            // 2. Translucent stretched afterimage silhouette ("vulto")
            for (int k = 0; k < 3; k++) {
                float gz = -0.25F + (p * 2.2F) - k * 0.55F;
                float ga = alpha * (0.38F - k * 0.10F);
                if (ga <= 0.02F) continue;
                float stretch = 0.42F + p * 0.55F;
                addVultoRibbon(buf, mat, 0.0F, 0.95F, gz, 0.34F, 0.82F, stretch, r, g, b, ga);
                addVultoRibbon(buf, mat, 0.0F, 1.56F, gz + 0.10F, 0.22F, 0.26F, stretch * 0.85F, 0.90F, 0.98F, 1.0F, ga * 1.15F);
            }

            BufferUploader.drawWithShader(buf.buildOrThrow());
            poseStack.popPose();
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
    }

    private static void addStreak(BufferBuilder buf, Matrix4f mat, float cx, float cy,
                                  float zTail, float zHead, float dx, float dy,
                                  float r, float g, float b, float a) {
        float zMid = zTail + (zHead - zTail) * 0.72F;
        buf.addVertex(mat, cx, cy, zTail).setColor(r, g, b, 0.0F);
        buf.addVertex(mat, cx - dx, cy - dy, zMid).setColor(r, g, b, a);
        buf.addVertex(mat, cx + dx, cy + dy, zMid).setColor(r, g, b, a);

        buf.addVertex(mat, cx - dx, cy - dy, zMid).setColor(r, g, b, a);
        buf.addVertex(mat, cx, cy, zHead).setColor(1.0F, 1.0F, 1.0F, a);
        buf.addVertex(mat, cx + dx, cy + dy, zMid).setColor(r, g, b, a);
    }

    private static void addVultoRibbon(BufferBuilder buf, Matrix4f mat,
                                       float cx, float cy, float cz,
                                       float halfW, float halfH, float stretchZ,
                                       float r, float g, float b, float a) {
        float zBack = cz - stretchZ;
        float zFwd = cz + stretchZ * 0.65F;

        buf.addVertex(mat, cx, cy - halfH, zBack).setColor(r, g, b, 0.0F);
        buf.addVertex(mat, cx, cy, zFwd).setColor(0.88F, 0.98F, 1.0F, a);
        buf.addVertex(mat, cx, cy + halfH, zBack).setColor(r, g, b, 0.0F);

        buf.addVertex(mat, cx - halfW, cy, zBack).setColor(r, g, b, 0.0F);
        buf.addVertex(mat, cx, cy, zFwd).setColor(0.88F, 0.98F, 1.0F, a);
        buf.addVertex(mat, cx + halfW, cy, zBack).setColor(r, g, b, 0.0F);
    }
}
