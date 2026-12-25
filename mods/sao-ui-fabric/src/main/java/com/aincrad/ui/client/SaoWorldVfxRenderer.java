package com.aincrad.ui.client;

import com.aincrad.combat.client.ClientStatsCache;
import com.aincrad.combat.client.SaoFont;
import com.aincrad.ui.SaoUiSounds;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 3D World SAO Overlays & Anime Polygon Death Shatter for Fabric 1.21.4:
 * - 3D Rotating Faceted Player Status Crystal
 * - 160 fine tumbling 3D aqua-emerald triangles synced to sao_particles_death.ogg
 * - 3D In-World VR Hologram "Result" (Exp / Col / Items) + "Congratulation!! LV UP!"
 */
public final class SaoWorldVfxRenderer {
    private static class ShatterBurst {
        final double x, y, z;
        final float halfW, halfH;
        int ageTicks = 0;
        final int delayTicks = 19;
        final int totalTicks = 55;
        final long seed;

        ShatterBurst(double x, double y, double z, float halfW, float halfH) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.halfW = halfW;
            this.halfH = halfH;
            this.seed = System.nanoTime();
        }
    }

    private static final ResourceLocation TEX_SAO_RESULT_CARD =
            ResourceLocation.fromNamespaceAndPath("saoui", "textures/gui/sao/sao_result_card.png");
    private static final ResourceLocation TEX_SAO_CONGRATS_BAR =
            ResourceLocation.fromNamespaceAndPath("saoui", "textures/gui/sao/sao_congrats_bar.png");

    private static final List<ShatterBurst> BURSTS = new ArrayList<>();
    private static final Map<Integer, Vec3> CRYSTAL_POS = new HashMap<>();
    private static final Map<Integer, Float> LAST_SEEN_ALIVE = new HashMap<>();
    private static long lastCrystalFrameNs = 0L;

    private SaoWorldVfxRenderer() {}

    public static synchronized void spawnDeathShatter(LivingEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            mc.level.playLocalSound(entity.getX(), entity.getY() + entity.getBbHeight() * 0.5, entity.getZ(),
                    SaoUiSounds.SAO_PARTICLES_DEATH, SoundSource.PLAYERS, 0.92F, 1.0F, false);
        }
        BURSTS.add(new ShatterBurst(entity.getX(), entity.getY() + entity.getBbHeight() * 0.5, entity.getZ(),
                Math.max(0.32F, entity.getBbWidth() * 0.55F), Math.max(0.45F, entity.getBbHeight() * 0.5F)));
    }

    public static synchronized void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.level != null && mc.player != null) {
            // Detect dying mobs client-side to spawn shatter bursts automatically
            for (var e : mc.level.entitiesForRendering()) {
                if (e instanceof Mob mob) {
                    if (mob.isDeadOrDying() && LAST_SEEN_ALIVE.remove(mob.getId()) != null) {
                        spawnDeathShatter(mob);
                    } else if (mob.isAlive()) {
                        LAST_SEEN_ALIVE.put(mob.getId(), mob.getHealth());
                    }
                }
            }
        }
        Iterator<ShatterBurst> it = BURSTS.iterator();
        while (it.hasNext()) {
            ShatterBurst b = it.next();
            b.ageTicks++;
            if (b.ageTicks >= b.totalTicks) it.remove();
        }
    }

    public static void renderWorld(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        PoseStack poseStack = context.matrixStack();
        Camera camera = context.camera();
        if (level == null || poseStack == null || camera == null || mc.options.hideGui) return;
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(false);
        Vec3 camPos = camera.getPosition();

        renderPlayerCrystals(poseStack, level, mc, camera, camPos, partialTick);
        renderShatterBursts(poseStack, camPos, partialTick);
        SaoCombatVfxRenderer.renderWorld(poseStack, camera, camPos, partialTick);
        renderWorldBattleResultHologram(poseStack, camera, camPos);
    }

    private static void renderPlayerCrystals(PoseStack poseStack, ClientLevel level, Minecraft mc, Camera camera, Vec3 camPos, float partialTick) {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(true);
        RenderSystem.setShader(CoreShaders.POSITION_COLOR);

        float time = (System.currentTimeMillis() % 12000L) / 1000.0F;
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        long nowNs = System.nanoTime();
        float dt = lastCrystalFrameNs == 0L ? 0.016F : Mth.clamp((nowNs - lastCrystalFrameNs) / 1_000_000_000.0F, 0.001F, 0.05F);
        lastCrystalFrameNs = nowNs;
        float followAlpha = 1.0F - (float) Math.exp(-18.0 * dt);

        for (Player p : level.players()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            if (p == mc.player && firstPerson) continue;
            if (p.distanceToSqr(camPos) > 48.0 * 48.0) continue;

            Vec3 pos = p.getPosition(partialTick);
            Vec3 baseOffset = com.aincrad.engine.anim.ArticulatedPlayerRenderer.getHeadCrystalOffset(p);
            float bob = Mth.sin(time * 3.0F + p.getId()) * 0.015F;
            Vec3 crystalWorld = pos.add(baseOffset.x, baseOffset.y + bob, baseOffset.z);

            poseStack.pushPose();
            poseStack.translate(crystalWorld.x - camPos.x, crystalWorld.y - camPos.y, crystalWorld.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(time * 85.0F));
            poseStack.scale(0.36F, 0.36F, 0.36F);

            float hpFrac = p.getHealth() / Math.max(1.0F, p.getMaxHealth());
            float cr = hpFrac > 0.5F ? 0.38F : (hpFrac > 0.2F ? 0.96F : 0.92F);
            float cg = hpFrac > 0.5F ? 0.88F : (hpFrac > 0.2F ? 0.82F : 0.22F);
            float cb = hpFrac > 0.5F ? 0.30F : (hpFrac > 0.2F ? 0.22F : 0.22F);
            drawCrystal(poseStack.last().pose(), cr, cg, cb, 0.95F);
            poseStack.popPose();
        }

        // 3D Curved Wrap-Around SAO Health Bars, Red Monster Crystals & SAO Nameplates above mobs & bosses
        AABB search = new AABB(camPos.x - 28, camPos.y - 14, camPos.z - 28, camPos.x + 28, camPos.y + 14, camPos.z + 28);
        List<LivingEntity> mobs = level.getEntitiesOfClass(LivingEntity.class, search, e -> {
            if (e instanceof Player || e instanceof net.minecraft.world.entity.decoration.ArmorStand) return false;
            if (!e.isAlive() || e.isInvisible()) return false;
            String cls = e.getClass().getName().toLowerCase(java.util.Locale.ROOT);
            if (cls.contains("afterimage") || cls.contains("clone") || cls.contains("ghost")
                    || cls.contains("shadow") || cls.contains("illusion") || cls.contains("decoy")
                    || cls.contains("dodge")) return false;
            return (e instanceof Mob) || cls.contains("dummy");
        });

        for (LivingEntity mob : mobs) {
            if (mob.distanceToSqr(camPos) > 26.0 * 26.0) continue;
            float maxHp = Math.max(1.0F, mob.getMaxHealth());
            float hp = Mth.clamp(mob.getHealth(), 0.0F, maxHp);
            boolean isBoss = maxHp >= 100.0F;
            int totalBars = isBoss ? (maxHp >= 300.0F ? 5 : 4) : 1;

            Vec3 pos = mob.getPosition(partialTick);
            double barY = pos.y + mob.getBbHeight() - 0.24;
            float mobYaw = -Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot);
            float radius = Math.max(0.66F, mob.getBbWidth() * 0.70F);
            float barH = isBoss ? 0.085F : 0.105F;
            float barStep = isBoss ? 0.115F : 0.145F;

            poseStack.pushPose();
            poseStack.translate(pos.x - camPos.x, barY - camPos.y, pos.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(mobYaw + 75.0F));

            float hpPerBar = maxHp / totalBars;
            int visibleBars = 0;
            for (int bIdx = 0; bIdx < totalBars; bIdx++) {
                float barFill = Mth.clamp((hp - bIdx * hpPerBar) / hpPerBar, 0.0F, 1.0F);
                visibleBars = bIdx + 1;
                poseStack.pushPose();
                poseStack.translate(0.0F, bIdx * barStep, 0.0F);
                drawCurvedSaoBar(poseStack.last().pose(), radius, barH, barFill);
                poseStack.popPose();
            }
            poseStack.popPose();

            // 3D Rotating Faceted Red Monster Crystal + Glow seated tightly above the mob's head/bars
            float stackTopY = (float) barY + Math.max(1, visibleBars) * barStep;
            float crystalScale = isBoss ? 0.68F : 0.40F;
            float crystalBob = Mth.sin(time * 3.6F + mob.getId() * 0.7F) * 0.012F;
            float crystalY = stackTopY + (isBoss ? 0.08F : 0.04F) + crystalBob;

            poseStack.pushPose();
            poseStack.translate(pos.x - camPos.x, crystalY - camPos.y, pos.z - camPos.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(mobYaw + time * (isBoss ? 80.0F : 98.0F) + mob.getId() * 37.0F));
            poseStack.scale(crystalScale, crystalScale, crystalScale);
            RenderSystem.setShader(CoreShaders.POSITION_COLOR);
            drawCrystal(poseStack.last().pose(), 0.96F, 0.14F, 0.18F, 0.96F);
            RenderSystem.depthMask(false);
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            poseStack.scale(1.30F, 1.30F, 1.30F);
            drawCrystal(poseStack.last().pose(), 1.00F, 0.18F, 0.22F, 0.30F);
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            poseStack.popPose();

            // SAO Stylized Nameplate cleanly right above the Red Crystal (never mirrored!)
            if (mc.font != null) {
                String rawName = mob.getDisplayName().getString();
                if (rawName != null && !rawName.isBlank()) {
                    String cleanName = rawName.replaceAll("§.", "").replaceAll("(?i)\\[boss\\]\\s*", "").trim();
                    if (!cleanName.isEmpty()) {
                        float nameY = crystalY + (isBoss ? 0.24F : 0.18F);
                        float textScale = isBoss ? 0.022F : 0.017F;
                        var nameComp = SaoFont.text(cleanName);
                        float halfW = mc.font.width(nameComp) * 0.5F;
                        float baseY = -7.0F;

                        poseStack.pushPose();
                        poseStack.translate(pos.x - camPos.x, nameY - camPos.y, pos.z - camPos.z);
                        poseStack.mulPose(camera.rotation());
                        poseStack.scale(textScale, -textScale, textScale);

                        RenderSystem.depthMask(false);
                        MultiBufferSource.BufferSource textBuf = mc.renderBuffers().bufferSource();

                        int outlineCol = 0xFF000000;
                        float oOff = 0.55F;
                        Matrix4f outMat = poseStack.last().pose();
                        mc.font.drawInBatch(nameComp, -halfW - oOff, baseY, outlineCol, false, outMat, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);
                        mc.font.drawInBatch(nameComp, -halfW + oOff, baseY, outlineCol, false, outMat, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);
                        mc.font.drawInBatch(nameComp, -halfW, baseY - oOff, outlineCol, false, outMat, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);
                        mc.font.drawInBatch(nameComp, -halfW, baseY + oOff, outlineCol, false, outMat, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);
                        textBuf.endBatch();

                        poseStack.translate(0.0F, 0.0F, 0.30F);
                        Matrix4f fgMat = poseStack.last().pose();
                        mc.font.drawInBatch(nameComp, -halfW, baseY, 0xFFFFFFFF, false, fgMat, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);
                        textBuf.endBatch();

                        RenderSystem.depthMask(true);
                        RenderSystem.setShader(CoreShaders.POSITION_COLOR);
                        poseStack.popPose();
                    }
                }
            }
        }

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void drawCurvedSaoBar(Matrix4f mat, float radius, float h, float fill) {
        final float arcDeg = 118.0F;
        final float startDeg = -arcDeg * 0.5F;
        final float padOuter = 0.018F;
        final float padInner = 0.008F;

        float r, g, b, rHi, gHi, bHi;
        if (fill > 0.5F) {
            r = 0.42F; g = 0.78F; b = 0.09F;
            rHi = 0.56F; gHi = 0.90F; bHi = 0.20F;
        } else if (fill > 0.22F) {
            r = 0.92F; g = 0.74F; b = 0.12F;
            rHi = 0.98F; gHi = 0.86F; bHi = 0.30F;
        } else {
            r = 0.88F; g = 0.16F; b = 0.22F;
            rHi = 0.98F; gHi = 0.34F; bHi = 0.38F;
        }

        RenderSystem.depthMask(false);
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);

        drawSteppedArcPass(buf, mat, radius, startDeg, arcDeg, h, 0.0F, 1.0F, padOuter, 0.13F, 0.16F, 0.20F, 0.95F, 0.13F, 0.16F, 0.20F);
        drawSteppedArcPass(buf, mat, radius + 0.008F, startDeg, arcDeg, h, 0.0F, 1.0F, padInner, 0.78F, 0.84F, 0.90F, 0.90F, 0.78F, 0.84F, 0.90F);
        drawSteppedArcPass(buf, mat, radius + 0.016F, startDeg, arcDeg, h, 0.0F, 1.0F, 0.0F, 0.10F, 0.13F, 0.17F, 0.92F, 0.10F, 0.13F, 0.17F);
        if (fill > 0.001F) {
            drawSteppedArcPass(buf, mat, radius + 0.025F, startDeg, arcDeg, h, 0.0F, Mth.clamp(fill, 0.0F, 1.0F), 0.0F, r, g, b, 0.98F, rHi, gHi, bHi);
        }

        BufferUploader.drawWithShader(buf.buildOrThrow());
        RenderSystem.depthMask(true);
    }

    private static float saoBarBottomFrac(float u) {
        if (u <= 0.54F) return 0.0F;
        if (u >= 0.59F) return 0.44F;
        return 0.44F * ((u - 0.54F) / 0.05F);
    }

    private static void drawSteppedArcPass(BufferBuilder buf, Matrix4f mat, float radius, float startDeg, float arcDeg,
                                           float h, float uMin, float uMax, float pad,
                                           float rBot, float gBot, float bBot, float a,
                                           float rTop, float gTop, float bTop) {
        final int steps = 28;
        final float slant = 0.024F;
        for (int i = 0; i < steps; i++) {
            float u0 = uMin + (uMax - uMin) * (i / (float) steps);
            float u1 = uMin + (uMax - uMin) * ((i + 1) / (float) steps);
            float yBot0 = saoBarBottomFrac(u0) * h - pad;
            float yBot1 = saoBarBottomFrac(u1) * h - pad;
            float yTop = h + pad;

            float aBot0 = (float) Math.toRadians(startDeg + arcDeg * u0);
            float aBot1 = (float) Math.toRadians(startDeg + arcDeg * u1);
            float uTop0 = u0 + slant * (1.0F - saoBarBottomFrac(u0));
            float uTop1 = u1 + slant * (1.0F - saoBarBottomFrac(u1));
            float aTop0 = (float) Math.toRadians(startDeg + arcDeg * uTop0);
            float aTop1 = (float) Math.toRadians(startDeg + arcDeg * uTop1);

            float xb0 = Mth.sin(aBot0) * radius, zb0 = Mth.cos(aBot0) * radius;
            float xb1 = Mth.sin(aBot1) * radius, zb1 = Mth.cos(aBot1) * radius;
            float xt0 = Mth.sin(aTop0) * radius, zt0 = Mth.cos(aTop0) * radius;
            float xt1 = Mth.sin(aTop1) * radius, zt1 = Mth.cos(aTop1) * radius;

            buf.addVertex(mat, xb0, yBot0, zb0).setColor(rBot, gBot, bBot, a);
            buf.addVertex(mat, xb1, yBot1, zb1).setColor(rBot, gBot, bBot, a);
            buf.addVertex(mat, xt1, yTop, zt1).setColor(rTop, gTop, bTop, a);

            buf.addVertex(mat, xb0, yBot0, zb0).setColor(rBot, gBot, bBot, a);
            buf.addVertex(mat, xt1, yTop, zt1).setColor(rTop, gTop, bTop, a);
            buf.addVertex(mat, xt0, yTop, zt0).setColor(rTop, gTop, bTop, a);
        }
    }

    private static void drawCrystal(Matrix4f mat, float r, float g, float b, float a) {
        float w = 0.095F, h = 0.19F;
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        float[][] ring = { {w, 0, 0}, {0, 0, w}, {-w, 0, 0}, {0, 0, -w} };
        for (int i = 0; i < 4; i++) {
            float[] p0 = ring[i], p1 = ring[(i + 1) % 4];
            float shade = (i % 2 == 0) ? 1.0F : 0.80F;
            tri3d(buf, mat, 0, h, 0, p0[0], 0, p0[2], p1[0], 0, p1[2], r * shade, g * shade, b * shade, a);
            tri3d(buf, mat, 0, -h, 0, p1[0], 0, p1[2], p0[0], 0, p0[2], r * shade * 0.78F, g * shade * 0.78F, b * shade * 0.78F, a);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());
    }

    private static void renderWorldBattleResultHologram(PoseStack poseStack, Camera camera, Vec3 camPos) {
        List<ClientStatsCache.BattleResultHologram> list = ClientStatsCache.snapshotActiveResults();
        if (list.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null) return;
        long nowMs = System.currentTimeMillis();

        for (ClientStatsCache.BattleResultHologram h : list) {
            float openT = Mth.clamp((nowMs - h.shownAtMs) / 260.0F, 0.0F, 1.0F);
            float easeIn = 1.0F - (float) Math.pow(1.0F - openT, 3.0);
            long remMs = Math.max(0L, h.untilMs - nowMs);
            float fadeOut = remMs < 450L ? Mth.clamp(remMs / 450.0F, 0.0F, 1.0F) : 1.0F;
            float alpha = easeIn * fadeOut;
            if (alpha <= 0.02F) continue;

            float bob = Mth.sin(((nowMs + (long) (h.x * 300)) % 4000L) / 4000.0F * 6.28318F) * 0.05F;
            float pop = 0.85F + 0.15F * easeIn;

            poseStack.pushPose();
            poseStack.translate(h.x - camPos.x, h.y + bob - camPos.y, h.z - camPos.z);
            poseStack.mulPose(camera.rotation());
            poseStack.mulPose(Axis.XP.rotationDegrees(-9.0F));
            poseStack.scale(pop, pop, pop);

            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);

            float cardW = 1.18F;
            float cardH = cardW * (560.0F / 512.0F);
            float hw = cardW * 0.5F;
            float hh = cardH * 0.5F;

            Matrix4f mat = poseStack.last().pose();
            RenderSystem.setShader(CoreShaders.POSITION_TEX_COLOR);
            RenderSystem.setShaderTexture(0, TEX_SAO_RESULT_CARD);
            BufferBuilder tb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            float cardAlpha = 0.90F * alpha;
            tb.addVertex(mat, -hw, -hh, 0.0F).setUv(0.0F, 1.0F).setColor(1.0F, 1.0F, 1.0F, cardAlpha);
            tb.addVertex(mat,  hw, -hh, 0.0F).setUv(1.0F, 1.0F).setColor(1.0F, 1.0F, 1.0F, cardAlpha);
            tb.addVertex(mat,  hw,  hh, 0.0F).setUv(1.0F, 0.0F).setColor(1.0F, 1.0F, 1.0F, cardAlpha);
            tb.addVertex(mat, -hw,  hh, 0.0F).setUv(0.0F, 0.0F).setColor(1.0F, 1.0F, 1.0F, cardAlpha);
            BufferUploader.drawWithShader(tb.buildOrThrow());

            MultiBufferSource.BufferSource textBuf = mc.renderBuffers().bufferSource();
            int dark = (Math.max(24, Math.round(235 * alpha)) << 24) | 0x24282E;
            float textScale = 0.0155F;
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.0F, 0.012F);
            poseStack.scale(textScale, -textScale, textScale);
            Matrix4f tMat = poseStack.last().pose();

            var expTxt = SaoFont.text(h.exp + " Exp");
            mc.font.drawInBatch(expTxt, -mc.font.width(expTxt) / 2.0F, -10.0F, dark, false,
                    tMat, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);

            var colTxt = SaoFont.text(h.col + " Col");
            mc.font.drawInBatch(colTxt, -mc.font.width(colTxt) / 2.0F, 6.0F, dark, false,
                    tMat, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);
            textBuf.endBatch();
            poseStack.popPose();

            if (h.leveledUp) {
                poseStack.pushPose();
                poseStack.translate(0.0F, hh + 0.16F, 0.0F);
                float barW = 1.32F * easeIn;
                float barH = barW * (48.0F / 640.0F);
                Matrix4f bMat = poseStack.last().pose();
                RenderSystem.setShader(CoreShaders.POSITION_TEX_COLOR);
                RenderSystem.setShaderTexture(0, TEX_SAO_CONGRATS_BAR);
                BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                float barY = 0.16F;
                bb.addVertex(bMat, -barW * 0.5F, barY - barH * 0.5F, 0.0F).setUv(0.0F, 1.0F).setColor(1.0F, 1.0F, 1.0F, 0.96F * alpha);
                bb.addVertex(bMat,  barW * 0.5F, barY - barH * 0.5F, 0.0F).setUv(1.0F, 1.0F).setColor(1.0F, 1.0F, 1.0F, 0.96F * alpha);
                bb.addVertex(bMat,  barW * 0.5F, barY + barH * 0.5F, 0.0F).setUv(1.0F, 0.0F).setColor(1.0F, 1.0F, 1.0F, 0.96F * alpha);
                bb.addVertex(bMat, -barW * 0.5F, barY + barH * 0.5F, 0.0F).setUv(0.0F, 0.0F).setColor(1.0F, 1.0F, 1.0F, 0.96F * alpha);
                BufferUploader.drawWithShader(bb.buildOrThrow());

                int white = (Math.max(24, Math.round(255 * alpha)) << 24) | 0xFFFFFF;
                float tS = 0.016F;
                poseStack.pushPose();
                poseStack.translate(0.0F, 0.0F, 0.015F);
                poseStack.scale(tS, -tS * 1.15F, tS);
                Matrix4f tm = poseStack.last().pose();

                var l1 = SaoFont.text("Congratulation!!");
                mc.font.drawInBatch(l1, -mc.font.width(l1) / 2.0F, -24.0F, white, false,
                        tm, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);

                String pName = mc.player != null ? ClientStatsCache.getDisplayName(mc.player.getName().getString()) : "Player";
                var l2 = SaoFont.text("LV UP! " + pName);
                mc.font.drawInBatch(l2, -mc.font.width(l2) / 2.0F, -2.0F, white, false,
                        tm, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);

                var l3 = SaoFont.text(h.prevLevel + "  ▶  " + h.newLevel);
                mc.font.drawInBatch(l3, -mc.font.width(l3) / 2.0F, 14.0F, white, false,
                        tm, textBuf, Font.DisplayMode.NORMAL, 0, 0xF000F0);

                textBuf.endBatch();
                poseStack.popPose();
                poseStack.popPose();
            }

            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            poseStack.popPose();
        }
    }

    private static synchronized void renderShatterBursts(PoseStack poseStack, Vec3 camPos, float partialTick) {
        if (BURSTS.isEmpty()) return;

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(CoreShaders.POSITION_COLOR);

        for (ShatterBurst b : BURSTS) {
            float tTick = b.ageTicks + partialTick;
            if (tTick < b.delayTicks) continue;
            float p = Mth.clamp((tTick - b.delayTicks) / (float) (b.totalTicks - b.delayTicks), 0.0F, 1.0F);
            float alpha = (1.0F - p) * (1.0F - p * 0.4F);

            poseStack.pushPose();
            poseStack.translate(b.x - camPos.x, b.y - camPos.y, b.z - camPos.z);
            Matrix4f mat = poseStack.last().pose();

            Random rng = new Random(b.seed);
            BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i < 160; i++) {
                float ox = (rng.nextFloat() * 2 - 1) * b.halfW;
                float oy = (rng.nextFloat() * 2 - 1) * b.halfH;
                float oz = (rng.nextFloat() * 2 - 1) * b.halfW;
                float vx = (rng.nextFloat() * 2 - 1) * 1.8F;
                float vy = rng.nextFloat() * 1.6F + 0.35F;
                float vz = (rng.nextFloat() * 2 - 1) * 1.8F;
                float sz = 0.025F + rng.nextFloat() * 0.036F;
                float px = ox + vx * p;
                float py = oy + vy * p - 0.55F * p * p;
                float pz = oz + vz * p;
                float spin = rng.nextFloat() * 6.28F + p * 8.0F;
                float cs = Mth.cos(spin) * sz, sn = Mth.sin(spin) * sz;
                boolean bright = (i % 3 == 0);
                float cr = bright ? 0.85F : 0.25F;
                float cg = 1.0F;
                float cb = bright ? 0.98F : 0.82F;
                tri3d(buf, mat, px, py + sz, pz, px + cs, py - sz * 0.6F, pz + sn, px - sn, py - sz * 0.5F, pz + cs, cr, cg, cb, alpha);
            }
            BufferUploader.drawWithShader(buf.buildOrThrow());
            poseStack.popPose();
        }

        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void tri3d(BufferBuilder buf, Matrix4f mat, float x0, float y0, float z0, float x1, float y1, float z1,
                              float x2, float y2, float z2, float r, float g, float b, float a) {
        buf.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        buf.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        buf.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
    }
}
