package com.aincrad.ui.client;

import com.aincrad.combat.client.*;

import com.aincrad.combat.AincradCombatMod;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Authentic SAO 3D In-World VR Floating Mini Field Map:
 * - Floats physically in 3D world space beside the player's left side with spring-damped VR inertia,
 *   angled inward like a projected NerveGear hologram (NOT glued flat to the 2D screen!).
 * - Toggleable with M (or Pinned in Field Map N); always explores terrain in the background.
 */
public final class SaoMinimapRenderer {
    private SaoMinimapRenderer() {}

    private static final int MAP_RES = 84;
    private static final ResourceLocation MINIMAP_TEX_ID =
            ResourceLocation.fromNamespaceAndPath(com.aincrad.ui.SaoUiFabricMod.MOD_ID, "dynamic/sao_minimap");
    private static final ResourceLocation WHITE_TEX =
            ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    private static DynamicTexture mapTex;
    private static boolean registered = false;
    private static long lastUpdateMs = 0L;

    // Smooth spring-damped 3D VR anchor state (gives true spatial inertia when turning/moving!)
    private static boolean vrInitialized = false;
    private static double vrX, vrY, vrZ;
    private static float vrYaw = 0.0F;
    private static float vrPitch = 0.0F;
    private static long lastVrFrameNs = 0L;

    /**
     * 2D HUD pass: explores terrain, draws active waypoint compass tag, and renders a 2D preview only in F8 UI Editor.
     */
    public static void render(GuiGraphics g, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) return;

        // Always explore in the background so Full Field Map (N) has full fog-of-war history!
        SaoFieldMapData.tickExplore(level, player);

        // Render followed waypoint compass badge if active
        if (SaoFieldMapData.followedWaypoint != null) {
            SaoFieldMapData.Waypoint wp = SaoFieldMapData.followedWaypoint;
            int dist = (int) Math.round(Math.hypot(wp.x - player.getX(), wp.z - player.getZ()));
            String tag = "◆ " + wp.name + "  " + dist + "m";
            int tw = mc.font.width(SaoFont.text(tag));
            int bx = screenW / 2 - tw / 2 - 6;
            int by = 8;
            g.fill(bx, by, bx + tw + 12, by + 14, 0xB80F172A);
            g.fill(bx, by + 13, bx + tw + 12, by + 14, wp.color);
            g.drawString(mc.font, SaoFont.text(tag), bx + 6, by + 3, 0xFFF8FAFC, false);
        }

        // Only draw 2D placeholder while in F8 UI Editor preview; in gameplay it renders as a 3D VR hologram!
        if (!SaoHudOverlay.editorPreviewMode) return;
        SaoUiLayoutConfig.Entry mmCfg = SaoUiLayoutConfig.get(SaoUiLayoutConfig.ID_MINIMAP);
        if (!mmCfg.visible) return;
        ensureTextureReady(mc, player);

        double guiScale = Math.max(1.0, mc.getWindow().getGuiScale());
        int physH = (int) Math.round(screenH * guiScale);
        float s = Math.max(0.65F, Math.min(1.6F, physH / 1080.0F));
        int boxW = Math.round(176 * s);
        int boxH = Math.round(166 * s);
        int headerH = Math.round(14 * s);
        int border = Math.max(3, Math.round(4 * s));
        int mx = Math.round(physH * 0.24F + (float) (mmCfg.offsetX * guiScale));
        int my = Math.round(physH * 0.36F + (float) (mmCfg.offsetY * guiScale));

        g.pose().pushPose();
        g.pose().scale((float) (1.0 / guiScale), (float) (1.0 / guiScale), 1.0F);
        g.pose().translate(mx + boxW * 0.5F, my + boxH * 0.5F, 0);
        g.pose().scale(mmCfg.scale, mmCfg.scale, 1.0F);
        g.pose().translate(-boxW * 0.5F, -boxH * 0.5F, 0);
        g.fill(0, 0, boxW, boxH, 0xCCF8FAFC);
        int mapW = boxW - border * 2;
        int mapH = boxH - headerH - border;
        g.blit(RenderType::guiTextured, MINIMAP_TEX_ID, border, headerH, 0.0F, 0.0F, mapW, mapH, mapW, mapH);
        g.pose().popPose();
    }

    /**
     * 3D World VR Pass: renders the SAO Mini-Map floating physically in 3D space beside the player!
     */
    public static void renderWorldVrMinimap(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.options.hideGui) {
            vrInitialized = false;
            return;
        }
        SaoUiLayoutConfig.Entry mmCfg = SaoUiLayoutConfig.get(SaoUiLayoutConfig.ID_MINIMAP);
        if (!mmCfg.visible || !SaoFieldMapData.pinnedMiniMap) {
            vrInitialized = false;
            return;
        }

        ensureTextureReady(mc, player);

        float partialTick = ctx.tickCounter().getGameTimeDeltaPartialTick(true);
        Camera camera = ctx.camera();
        Vec3 camPos = camera.getPosition();

        // Target 3D anchor: floating smoothly beside the player's left side in world space
        float targetYaw = Mth.lerp(partialTick, player.yRotO, player.getYRot());
        float targetPitch = Mth.clamp(Mth.lerp(partialTick, player.xRotO, player.getXRot()) * 0.35F, -18.0F, 18.0F);
        double px = Mth.lerp(partialTick, player.xo, player.getX());
        double py = Mth.lerp(partialTick, player.yo, player.getY()) + player.getEyeHeight();
        double pz = Mth.lerp(partialTick, player.zo, player.getZ());

        double yawRad = Math.toRadians(targetYaw);
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        double leftX = Math.cos(yawRad);
        double leftZ = Math.sin(yawRad);

        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        double fwdDist = firstPerson ? 1.15 : -0.78;
        double leftDist = (firstPerson ? 0.64 : 0.96) - (mmCfg.offsetX * 0.004);
        double yOff = (firstPerson ? -0.14 : 0.02) - (mmCfg.offsetY * 0.004);

        double tx = px + fwdX * fwdDist + leftX * leftDist;
        double ty = py + yOff;
        double tz = pz + fwdZ * fwdDist + leftZ * leftDist;

        long nowNs = System.nanoTime();
        float dt = lastVrFrameNs == 0L ? 0.016F : Mth.clamp((nowNs - lastVrFrameNs) / 1_000_000_000.0F, 0.001F, 0.08F);
        lastVrFrameNs = nowNs;

        if (!vrInitialized || Math.hypot(tx - vrX, tz - vrZ) > 6.0) {
            vrX = tx;
            vrY = ty;
            vrZ = tz;
            vrYaw = targetYaw;
            vrPitch = targetPitch;
            vrInitialized = true;
        } else {
            // Spring-damped spatial follow so the VR slate glides naturally in 3D space!
            float posAlpha = 1.0F - (float) Math.exp(-11.5F * dt);
            float rotAlpha = 1.0F - (float) Math.exp(-8.5F * dt);
            vrX = Mth.lerp(posAlpha, vrX, tx);
            vrY = Mth.lerp(posAlpha, vrY, ty);
            vrZ = Mth.lerp(posAlpha, vrZ, tz);
            vrYaw = vrYaw + Mth.wrapDegrees(targetYaw - vrYaw) * rotAlpha;
            vrPitch = Mth.lerp(rotAlpha, vrPitch, targetPitch);
        }

        // Gentle VR levitation hover bob
        double bob = Math.sin(System.currentTimeMillis() / 520.0) * 0.018;

        PoseStack pose = ctx.matrixStack();
        MultiBufferSource consumers = ctx.consumers();
        if (pose == null || consumers == null) return;

        float scale = Mth.clamp(mmCfg.scale, 0.5F, 2.0F);
        float panelW = (firstPerson ? 0.44F : 0.66F) * scale;
        float panelH = panelW * 0.94F;
        float border = panelW * 0.032F;
        float headerH = panelH * 0.085F;

        pose.pushPose();
        pose.translate(vrX - camPos.x, vrY + bob - camPos.y, vrZ - camPos.z);
        // Face back toward the player, angled inward ~22 deg like a wrist/shoulder VR hologram!
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - vrYaw + 22.0F));
        pose.mulPose(Axis.XP.rotationDegrees(vrPitch + 7.0F));

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);

        Matrix4f mat = pose.last().pose();
        float hw = panelW * 0.5F;
        float hh = panelH * 0.5F;

        // 1. Subtle outer cyan VR holographic glow aura behind the slate
        VertexConsumer vcWhite = consumers.getBuffer(RenderType.entityTranslucent(WHITE_TEX));
        float glow = border * 1.4F;
        emitQuad(vcWhite, mat, -hw - glow, -hh - glow, hw + glow, hh + glow, -0.004F, 120, 215, 255, 52);

        // 2. Translucent frosted SAO white-glass VR frame (floating glass panel)
        emitQuad(vcWhite, mat, -hw, -hh, hw, hh, -0.001F, 244, 248, 252, 208);
        // Crisp top VR header strip + glowing orange accent hairline
        emitQuad(vcWhite, mat, -hw, hh - headerH, hw, hh, 0.0005F, 255, 255, 255, 232);
        emitQuad(vcWhite, mat, -hw + border, hh - headerH, hw - border, hh - headerH + border * 0.35F, 0.001F, 242, 169, 0, 225);

        // 3. Live explored SAO Topographic Map quad
        float mL = -hw + border;
        float mR = hw - border;
        float mB = -hh + border;
        float mT = hh - headerH - border * 0.45F;
        VertexConsumer vcMap = consumers.getBuffer(RenderType.entityTranslucent(MINIMAP_TEX_ID));
        emitTexturedQuad(vcMap, mat, mL, mB, mR, mT, 0.002F, 255, 255, 255, 226);

        // 4. Crisp 3D Orange SAO Player Directional Arrow in center of the VR map
        pose.pushPose();
        pose.translate((mL + mR) * 0.5F, (mB + mT) * 0.5F, 0.0045F);
        pose.mulPose(Axis.ZP.rotationDegrees(-(player.getYRot() + 180.0F)));
        Matrix4f aMat = pose.last().pose();
        VertexConsumer vcArrow = consumers.getBuffer(RenderType.entityTranslucent(WHITE_TEX));
        float ar = panelW * 0.048F;
        // White outline chevron + orange core chevron
        emitTri(vcArrow, aMat, 0.0F, ar * 1.35F, -ar * 1.05F, -ar * 0.95F, ar * 1.05F, -ar * 0.95F, 0.0F, 255, 255, 255, 240);
        emitTri(vcArrow, aMat, 0.0F, ar * 1.05F, -ar * 0.72F, -ar * 0.70F, ar * 0.72F, -ar * 0.70F, 0.001F, 245, 158, 11, 255);
        pose.popPose();

        RenderSystem.depthMask(true);
        pose.popPose();
    }

    private static void emitQuad(VertexConsumer vc, Matrix4f mat, float x0, float y0, float x1, float y1, float z,
                                 int r, int g, int b, int a) {
        int light = LightTexture.FULL_BRIGHT;
        vc.addVertex(mat, x0, y0, z).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x1, y0, z).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x1, y1, z).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x0, y1, z).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
    }

    private static void emitTexturedQuad(VertexConsumer vc, Matrix4f mat, float x0, float y0, float x1, float y1, float z,
                                         int r, int g, int b, int a) {
        int light = LightTexture.FULL_BRIGHT;
        vc.addVertex(mat, x0, y0, z).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x1, y0, z).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x1, y1, z).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x0, y1, z).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
    }

    private static void emitTri(VertexConsumer vc, Matrix4f mat, float x0, float y0, float x1, float y1, float x2, float y2,
                                float z, int r, int g, int b, int a) {
        int light = LightTexture.FULL_BRIGHT;
        vc.addVertex(mat, x0, y0, z).setColor(r, g, b, a).setUv(0.5F, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x1, y1, z).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x2, y2, z).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x2, y2, z).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
    }

    private static void ensureTextureReady(Minecraft mc, Player player) {
        if (!registered) {
            mapTex = new DynamicTexture(MAP_RES, MAP_RES, true);
            mc.getTextureManager().register(MINIMAP_TEX_ID, mapTex);
            registered = true;
        }
        long now = System.currentTimeMillis();
        if (now - lastUpdateMs > 180L) {
            lastUpdateMs = now;
            updateMiniMapPixels(player);
        }
    }

    private static void updateMiniMapPixels(Player player) {
        NativeImage img = mapTex.getPixels();
        if (img == null) return;

        int pcx = Math.floorDiv((int) Math.floor(player.getX()), SaoFieldMapData.CELL_BLOCKS);
        int pcz = Math.floorDiv((int) Math.floor(player.getZ()), SaoFieldMapData.CELL_BLOCKS);
        int half = MAP_RES / 2;

        for (int dy = 0; dy < MAP_RES; dy++) {
            int cz = pcz + (dy - half);
            for (int dx = 0; dx < MAP_RES; dx++) {
                int cx = pcx + (dx - half);
                int argb = SaoFieldMapData.sampleStyledPixel(cx, cz);
                img.setPixel(dx, dy, argb == 0 ? 0xD8D4CC9E : argb);
            }
        }
        mapTex.upload();
    }
}
