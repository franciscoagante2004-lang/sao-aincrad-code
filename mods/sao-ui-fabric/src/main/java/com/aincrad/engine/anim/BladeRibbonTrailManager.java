package com.aincrad.engine.anim;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * SAO Forge-style Sword Skill Ribbon Trail & Blue Skill Sparks Renderer for Fabric 1.21.4:
 * - Catmull-Rom cubic spline subdivision (3 sub-steps per segment) for silky-smooth curves
 * - 3 concentric additive glowing cyan-white ribbon layers matching Forge's SaoCombatVfxRenderer
 * - Luminous cyan-blue SAO Sword Skill spark particles trailing off the glowing blade
 */
public final class BladeRibbonTrailManager {
    private static final class TrailPoint {
        final Vec3 hilt;
        final Vec3 tip;
        final long timeMs;

        TrailPoint(Vec3 hilt, Vec3 tip, long timeMs) {
            this.hilt = hilt;
            this.tip = tip;
            this.timeMs = timeMs;
        }
    }

    private static final class SkillBlueSpark {
        double x, y, z;
        final double vx, vy, vz;
        final float size;
        final long createdMs;
        final long lifetimeMs;
        final boolean whiteCore;

        SkillBlueSpark(double x, double y, double z, double vx, double vy, double vz,
                       float size, long createdMs, long lifetimeMs, boolean whiteCore) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
            this.size = size;
            this.createdMs = createdMs;
            this.lifetimeMs = lifetimeMs;
            this.whiteCore = whiteCore;
        }
    }

    private static final Map<String, Deque<TrailPoint>> STREAMS = new ConcurrentHashMap<>();
    private static final List<SkillBlueSpark> SKILL_SPARKS = new CopyOnWriteArrayList<>();
    private static final Random RNG = new Random();
    private static final long MAX_AGE_MS = 230L;

    private BladeRibbonTrailManager() {}

    public static void recordFromJointMatrix(UUID playerId, String handTag, Matrix4f jointMat,
                                              float bodyYawDeg, Vec3 entityPos, ItemStack weapon) {
        if (jointMat == null) return;
        // Epic Fight Z-up (+Y forward, +Z up) -> MC world space
        Vector3f baseLocal = new Vector3f(0.0F, 0.0F, -0.15F);
        Vector3f tipLocal = new Vector3f(0.0F, 0.0F, -1.35F);
        jointMat.transformPosition(baseLocal);
        jointMat.transformPosition(tipLocal);

        float rad = (float) Math.toRadians(180.0F - bodyYawDeg);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        float scale = 0.9375F;

        Vec3 hiltWorld = toWorld(baseLocal, cos, sin, scale, entityPos);
        Vec3 tipWorld = toWorld(tipLocal, cos, sin, scale, entityPos);
        long nowMs = System.currentTimeMillis();

        // Emit luminous cyan-blue SAO Sword Skill spark particles trailing off the glowing blade!
        if (SKILL_SPARKS.size() < 48 && RNG.nextFloat() < 0.55F) {
            Vec3 pt = hiltWorld.lerp(tipWorld, 0.20 + RNG.nextDouble() * 0.85);
            double vx = (RNG.nextDouble() - 0.5) * 0.85;
            double vy = (RNG.nextDouble() - 0.35) * 0.75;
            double vz = (RNG.nextDouble() - 0.5) * 0.85;
            SKILL_SPARKS.add(new SkillBlueSpark(
                    pt.x, pt.y, pt.z, vx, vy, vz,
                    0.016F + RNG.nextFloat() * 0.022F,
                    nowMs, 340L + RNG.nextInt(240), RNG.nextFloat() < 0.38F));
        }

        String key = playerId.toString() + ":" + handTag;
        Deque<TrailPoint> q = STREAMS.computeIfAbsent(key, k -> new ArrayDeque<>());
        TrailPoint prev = q.peekLast();
        com.aincrad.ui.client.SaoCombatVfxRenderer.recordBladeSwing(
                playerId,
                hiltWorld.lerp(tipWorld, 0.55),
                prev != null ? tipWorld.subtract(prev.tip) : null);
        // ONLY record trail samples when the blade is actually swinging (never when stationary!)
        if (prev == null || prev.tip.distanceToSqr(tipWorld) > 0.0045) {
            q.addLast(new TrailPoint(hiltWorld, tipWorld, nowMs));
            while (q.size() > 16) {
                q.pollFirst();
            }
        }
    }

    private static Vec3 toWorld(Vector3f efLocal, float cos, float sin, float scale, Vec3 entityPos) {
        float mx = efLocal.x * scale;
        float my = efLocal.z * scale;
        float mz = efLocal.y * scale;
        double wx = entityPos.x + (mx * cos + mz * sin);
        double wy = entityPos.y + my;
        double wz = entityPos.z + (-mx * sin + mz * cos);
        return new Vec3(wx, wy, wz);
    }

    public static void renderWorld(WorldRenderContext context) {
        if (STREAMS.isEmpty() && SKILL_SPARKS.isEmpty()) return;
        PoseStack poseStack = context.matrixStack();
        Camera camera = context.camera();
        if (poseStack == null || camera == null) return;

        long nowMs = System.currentTimeMillis();
        Vec3 camPos = camera.getPosition();

        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(CoreShaders.POSITION_COLOR);

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = poseStack.last().pose();

        Iterator<Map.Entry<String, Deque<TrailPoint>>> it = STREAMS.entrySet().iterator();
        while (it.hasNext()) {
            Deque<TrailPoint> q = it.next().getValue();
            while (!q.isEmpty() && (nowMs - q.peekFirst().timeMs) > 340L) {
                q.pollFirst();
            }
            if (q.size() < 2) {
                if (q.isEmpty()) it.remove();
                continue;
            }
            drawSmoothCurvedTrail(mat, q, nowMs);
        }

        if (!SKILL_SPARKS.isEmpty()) {
            renderSkillSparks(mat, nowMs);
        }

        poseStack.popPose();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void drawSmoothCurvedTrail(Matrix4f mat, Deque<TrailPoint> q, long nowMs) {
        List<TrailPoint> raw = new ArrayList<>(q);
        int n = raw.size();
        if (n < 2) return;

        // Skip drawing if the blade barely moved
        double arcMoved = 0.0;
        for (int i = 0; i < n - 1; i++) {
            arcMoved += raw.get(i).tip.distanceTo(raw.get(i + 1).tip);
        }
        if (arcMoved < 0.20) return;

        final int subSteps = 3;
        final float maxAge = (float) MAX_AGE_MS;
        List<Vec3> hilts = new ArrayList<>((n - 1) * subSteps + 1);
        List<Vec3> tips = new ArrayList<>((n - 1) * subSteps + 1);
        List<Float> alphas = new ArrayList<>((n - 1) * subSteps + 1);

        for (int i = 0; i < n - 1; i++) {
            TrailPoint p0 = raw.get(Math.max(0, i - 1));
            TrailPoint p1 = raw.get(i);
            TrailPoint p2 = raw.get(i + 1);
            TrailPoint p3 = raw.get(Math.min(n - 1, i + 2));

            for (int s = 0; s < subSteps; s++) {
                float t = s / (float) subSteps;
                hilts.add(catmullRom(p0.hilt, p1.hilt, p2.hilt, p3.hilt, t));
                tips.add(catmullRom(p0.tip, p1.tip, p2.tip, p3.tip, t));
                float timeLerp = Mth.lerp(t, (float) (nowMs - p1.timeMs), (float) (nowMs - p2.timeMs));
                float a = Mth.clamp(1.0F - timeLerp / maxAge, 0.0F, 1.0F);
                alphas.add(a * a);
            }
        }
        TrailPoint last = raw.get(n - 1);
        hilts.add(last.hilt);
        tips.add(last.tip);
        float lastA = Mth.clamp(1.0F - (nowMs - last.timeMs) / maxAge, 0.0F, 1.0F);
        alphas.add(lastA * lastA);

        int m = hilts.size();
        if (m < 2) return;

        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        boolean any = false;
        for (int i = 0; i < m - 1; i++) {
            Vec3 h0 = hilts.get(i), h1 = hilts.get(i + 1);
            Vec3 t0 = tips.get(i), t1 = tips.get(i + 1);
            float a0 = alphas.get(i);
            float a1 = alphas.get(i + 1);
            if (a0 <= 0.005F && a1 <= 0.005F) continue;
            any = true;

            float lead1 = (i == m - 2) ? 0.92F : 1.0F;

            // Pass 1: Wide soft outer sky-blue glow ribbon
            Vec3 base0 = h0.lerp(t0, 0.02);
            Vec3 base1 = h1.lerp(t1, 0.02);
            quadTrail(buf, mat, base0, t0, t1, base1,
                    0.18F, 0.74F, 1.00F,
                    a0 * 0.14F, a0 * 0.56F,
                    a1 * 0.56F * lead1, a1 * 0.14F * lead1);

            // Pass 2: Electric cyan mid ribbon
            Vec3 mid0 = h0.lerp(t0, 0.25);
            Vec3 mid1 = h1.lerp(t1, 0.25);
            quadTrail(buf, mat, mid0, t0, t1, mid1,
                    0.46F, 0.90F, 1.00F,
                    a0 * 0.20F, a0 * 0.76F,
                    a1 * 0.76F * lead1, a1 * 0.20F * lead1);

            // Pass 3: Razor-bright white-cyan cutting edge along outer 38% of blade
            Vec3 core0 = h0.lerp(t0, 0.62);
            Vec3 core1 = h1.lerp(t1, 0.62);
            quadTrail(buf, mat, core0, t0, t1, core1,
                    0.90F, 0.99F, 1.00F,
                    a0 * 0.24F, a0 * 0.94F,
                    a1 * 0.94F * lead1, a1 * 0.24F * lead1);
        }
        if (any) {
            var mesh = buf.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        }
    }

    private static void renderSkillSparks(Matrix4f mat, long nowMs) {
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        boolean any = false;
        for (SkillBlueSpark s : SKILL_SPARKS) {
            long age = nowMs - s.createdMs;
            if (age >= s.lifetimeMs) {
                SKILL_SPARKS.remove(s);
                continue;
            }
            float t = age / (float) s.lifetimeMs;
            float a = (1.0F - t) * (1.0F - t);
            float sec = age / 1000.0F;
            double sx = s.x + s.vx * sec;
            double sy = s.y + s.vy * sec - 0.5 * 0.9 * sec * sec;
            double sz = s.z + s.vz * sec;
            float szNow = s.size * (1.0F - 0.45F * t);

            float r = s.whiteCore ? 0.85F : 0.25F;
            float g = s.whiteCore ? 0.98F : 0.82F;
            float b = 1.00F;

            // Diamond star spark in 3D
            buf.addVertex(mat, (float) sx, (float) (sy + szNow), (float) sz).setColor(r, g, b, a);
            buf.addVertex(mat, (float) (sx + szNow), (float) sy, (float) sz).setColor(r, g, b, a);
            buf.addVertex(mat, (float) sx, (float) (sy - szNow), (float) sz).setColor(r, g, b, a);

            buf.addVertex(mat, (float) sx, (float) (sy + szNow), (float) sz).setColor(r, g, b, a);
            buf.addVertex(mat, (float) sx, (float) (sy - szNow), (float) sz).setColor(r, g, b, a);
            buf.addVertex(mat, (float) (sx - szNow), (float) sy, (float) sz).setColor(r, g, b, a);
            any = true;
        }
        if (any) {
            BufferUploader.drawWithShader(buf.buildOrThrow());
        } else {
            buf.build();
        }
    }

    private static void quadTrail(BufferBuilder buf, Matrix4f mat,
                                  Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                                  float r, float g, float b,
                                  float a0, float a1, float a2, float a3) {
        buf.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setColor(r, g, b, a0);
        buf.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, a1);
        buf.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a2);

        buf.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setColor(r, g, b, a0);
        buf.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a2);
        buf.addVertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).setColor(r, g, b, a3);
    }

    private static Vec3 catmullRom(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float t) {
        double t2 = t * t;
        double t3 = t2 * t;
        double x = 0.5 * ((2.0 * p1.x) + (-p0.x + p2.x) * t + (2.0 * p0.x - 5.0 * p1.x + 4.0 * p2.x - p3.x) * t2 + (-p0.x + 3.0 * p1.x - 3.0 * p2.x + p3.x) * t3);
        double y = 0.5 * ((2.0 * p1.y) + (-p0.y + p2.y) * t + (2.0 * p0.y - 5.0 * p1.y + 4.0 * p2.y - p3.y) * t2 + (-p0.y + 3.0 * p1.y - 3.0 * p2.y + p3.y) * t3);
        double z = 0.5 * ((2.0 * p1.z) + (-p0.z + p2.z) * t + (2.0 * p0.z - 5.0 * p1.z + 4.0 * p2.z - p3.z) * t2 + (-p0.z + 3.0 * p1.z - 3.0 * p2.z + p3.z) * t3);
        return new Vec3(x, y, z);
    }
}
