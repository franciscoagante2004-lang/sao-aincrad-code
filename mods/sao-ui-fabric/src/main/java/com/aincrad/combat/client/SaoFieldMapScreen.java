package com.aincrad.combat.client;

import com.aincrad.combat.AincradCombatMod;
import com.aincrad.ui.SaoUiSounds;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Full-Screen Interactive SAO Field Map (1.21.4 Fabric port of Forge HD mipmapped Field Map).
 */
public class SaoFieldMapScreen extends Screen {

    private static final int TEX_W = 480;
    private static final int TEX_H = 300;
    private static final ResourceLocation FULL_MAP_TEX_ID =
            ResourceLocation.fromNamespaceAndPath(AincradCombatMod.MOD_ID, "dynamic/sao_field_map_full");

    private static DynamicTexture mapTex;
    private static boolean texRegistered = false;

    private double centerX;
    private double centerZ;
    private float zoom = 2.0F;
    private boolean dragging = false;
    private double lastDragX, lastDragY;
    private boolean showWaypoints = true;
    private boolean dirty = true;
    private long lastRebuildMs = 0L;
    private final long openedAtMs = System.currentTimeMillis();
    private long closingAtMs = 0L;

    public SaoFieldMapScreen() {
        super(Component.literal("Field Map"));
        Player p = Minecraft.getInstance().player;
        if (SaoFieldMapData.hasSavedView) {
            this.centerX = SaoFieldMapData.savedCenterX;
            this.centerZ = SaoFieldMapData.savedCenterZ;
            this.zoom = SaoFieldMapData.savedZoom;
        } else if (p != null) {
            this.centerX = p.getX();
            this.centerZ = p.getZ();
        }
        if (p != null) {
            SaoFieldMapData.tickExplore(Minecraft.getInstance().level, p, 1024, true);
        }
    }

    private void saveView() {
        SaoFieldMapData.hasSavedView = true;
        SaoFieldMapData.savedCenterX = this.centerX;
        SaoFieldMapData.savedCenterZ = this.centerZ;
        SaoFieldMapData.savedZoom = this.zoom;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        saveView();
        SaoFieldMapData.saveToDiskAsync();
        if (closingAtMs == 0L) {
            closingAtMs = System.currentTimeMillis();
            if (this.minecraft != null) {
                this.minecraft.getSoundManager().play(
                        SimpleSoundInstance.forUI(SaoUiSounds.SAO_MENU_CLOSE, 1.0F, 0.65F));
            }
        }
    }

    private void ensureTexture() {
        if (!texRegistered && this.minecraft != null) {
            mapTex = new DynamicTexture(TEX_W, TEX_H, true);
            this.minecraft.getTextureManager().register(FULL_MAP_TEX_ID, mapTex);
            texRegistered = true;
        }
    }

    private void rebuildTexture() {
        if (mapTex == null) return;
        long now = System.currentTimeMillis();
        if (now - lastRebuildMs < 33L) return;
        lastRebuildMs = now;
        NativeImage img = mapTex.getPixels();
        if (img == null) return;

        double cellsPerPx = 1.0 / zoom;
        double baseCx = centerX / SaoFieldMapData.CELL_BLOCKS;
        double baseCz = centerZ / SaoFieldMapData.CELL_BLOCKS;

        for (int py = 0; py < TEX_H; py++) {
            int cz = (int) Math.floor(baseCz + (py - TEX_H * 0.5) * cellsPerPx);
            for (int px = 0; px < TEX_W; px++) {
                int cx = (int) Math.floor(baseCx + (px - TEX_W * 0.5) * cellsPerPx);
                int argb = SaoFieldMapData.sampleFastPixel(cx, cz, cellsPerPx);
                img.setPixel(px, py, argb == 0 ? 0xFFD4CC9E : argb);
            }
        }
        mapTex.upload();
        dirty = false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft == null || this.minecraft.player == null) return;
        if (SaoFieldMapData.tickExplore(this.minecraft.level, this.minecraft.player, 1024, lastRebuildMs == 0L)) {
            dirty = true;
        }
        float animT;
        if (closingAtMs > 0L) {
            float cp = Mth.clamp((System.currentTimeMillis() - closingAtMs) / 160.0F, 0.0F, 1.0F);
            if (cp >= 1.0F) {
                super.onClose();
                return;
            }
            float inv = 1.0F - cp;
            animT = inv * inv * inv;
        } else {
            float op = Mth.clamp((System.currentTimeMillis() - openedAtMs) / 210.0F, 0.0F, 1.0F);
            float inv = 1.0F - op;
            animT = 1.0F - inv * inv * inv;
        }
        ensureTexture();
        if (dirty) rebuildTexture();

        double guiScale = Math.max(1.0, this.minecraft.getWindow().getGuiScale());
        int physW = (int) Math.round(this.width * guiScale);
        int physH = (int) Math.round(this.height * guiScale);
        float s = Math.max(0.65F, Math.min(1.6F, physH / 1080.0F));
        double pmx = mouseX * guiScale;
        double pmy = mouseY * guiScale;

        int frameW = Math.round(physW * 0.72F);
        int frameH = Math.round(physH * 0.78F);
        int fx = (physW - frameW) / 2;
        int fy = Math.round(physH * 0.11F);
        int headerH = Math.round(44 * s);
        int border = Math.max(3, Math.round(4 * s));

        int mapX = fx + border;
        int mapY = fy + headerH;
        int mapW = frameW - border * 2;
        int mapH = frameH - headerH - border;

        float scaleX = 0.92F + 0.08F * animT;
        float scaleY = 0.06F + 0.94F * animT;
        float pivotX = fx + frameW * 0.5F;
        float pivotY = fy + frameH * 0.5F;

        g.pose().pushPose();
        g.pose().scale((float) (1.0 / guiScale), (float) (1.0 / guiScale), 1.0F);
        g.pose().translate(pivotX, pivotY, 0.0F);
        g.pose().scale(scaleX, scaleY, 1.0F);
        g.pose().translate(-pivotX, -pivotY, 0.0F);

        g.fill(fx, fy, fx + frameW, fy + headerH, 0xF5F8FAFC);
        g.fill(fx, fy + headerH, fx + border, fy + frameH, 0xF5F8FAFC);
        g.fill(fx + frameW - border, fy + headerH, fx + frameW, fy + frameH, 0xF5F8FAFC);
        g.fill(fx, fy + frameH - border, fx + frameW, fy + frameH, 0xF5F8FAFC);
        g.fill(mapX, mapY, mapX + mapW, mapY + 1, 0x5594A3B8);

        int iconSz = Math.round(24 * s);
        int iconX = fx + Math.round(14 * s);
        int iconY = fy + (headerH - iconSz) / 2;
        g.fill(iconX, iconY, iconX + iconSz, iconY + iconSz, 0xFF334155);
        g.fill(iconX + Math.round(5 * s), iconY + Math.round(6 * s), iconX + iconSz - Math.round(5 * s), iconY + iconSz - Math.round(6 * s), 0xFFF8FAFC);

        g.pose().pushPose();
        float hScale = 1.15F * s;
        g.pose().translate(iconX + iconSz + Math.round(12 * s), fy + Math.round(12 * s), 0);
        g.pose().scale(hScale, hScale, 1.0F);
        g.drawString(this.font, SaoFont.hdText("Field Map"), 0, 0, 0xFF1E293B, false);
        g.pose().popPose();

        g.pose().pushPose();
        g.pose().translate(iconX + iconSz + Math.round(118 * s), fy + Math.round(12 * s), 0);
        g.pose().scale(hScale, hScale, 1.0F);
        g.drawString(this.font, SaoFont.hdText("Floor 1"), 0, 0, 0xFF64748B, false);
        g.pose().popPose();

        int btnH = Math.round(28 * s);
        int btnY = fy + (headerH - btnH) / 2;
        int btnW = Math.round(108 * s);
        int btnGap = Math.round(10 * s);
        int centerBtnX = fx + frameW - border - btnW - Math.round(8 * s);
        int pinBtnX = centerBtnX - btnW - btnGap;
        int wpBtnX = pinBtnX - btnW - btnGap;

        drawHeaderButton(g, wpBtnX, btnY, btnW, btnH, showWaypoints ? "Waypoints" : "WP: Off",
                0xFF94A3B8, 0xFF64748B, pmx, pmy, s);
        drawHeaderButton(g, pinBtnX, btnY, btnW, btnH, SaoFieldMapData.pinnedMiniMap ? "Unpin" : "Pin",
                0xFFE59B28, 0xFFF59E0B, pmx, pmy, s);
        drawHeaderButton(g, centerBtnX, btnY, btnW, btnH, "Center",
                0xFFE59B28, 0xFFF59E0B, pmx, pmy, s);

        g.enableScissor(mapX, mapY, mapX + mapW, mapY + mapH);
        g.fill(mapX, mapY, mapX + mapW, mapY + mapH, 0xFFD4CC9E);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(RenderType::guiTextured, FULL_MAP_TEX_ID, mapX, mapY, 0.0F, 0.0F, mapW, mapH, mapW, mapH);

        if (showWaypoints) {
            for (SaoFieldMapData.Waypoint wp : SaoFieldMapData.WAYPOINTS) {
                int sx = worldToScreenX(wp.x, mapX, mapW);
                int sz = worldToScreenY(wp.z, mapY, mapH);
                boolean followed = (SaoFieldMapData.followedWaypoint == wp);
                int szPx = Math.round((followed ? 9 : 7) * s);
                for (int dy = -szPx; dy <= szPx; dy++) {
                    int half = szPx - Math.abs(dy);
                    g.fill(sx - half, sz + dy, sx + half + 1, sz + dy + 1, wp.color);
                }
                g.fill(sx - 2, sz - 2, sx + 2, sz + 2, 0xFFFFFFFF);
                g.pose().pushPose();
                float lScale = 0.78F * s;
                g.pose().translate(sx + szPx + Math.round(4 * s), sz - Math.round(6 * s), 0);
                g.pose().scale(lScale, lScale, 1.0F);
                g.drawString(this.font, SaoFont.hdText(wp.name + (followed ? " ★" : "")), 0, 0, 0xFFFFFFFF, true);
                g.pose().popPose();
            }
        }

        Player player = this.minecraft.player;
        int px = worldToScreenX(player.getX(), mapX, mapW);
        int pz = worldToScreenY(player.getZ(), mapY, mapH);
        drawPlayerArrow(g, px, pz, player.getYRot() + 180.0F, Math.round(11 * s));

        g.disableScissor();

        int coordX = (int) Math.floor(screenToWorldX(pmx, mapX, mapW));
        int coordZ = (int) Math.floor(screenToWorldZ(pmy, mapY, mapH));
        if (pmx < mapX || pmx > mapX + mapW || pmy < mapY || pmy > mapY + mapH) {
            coordX = (int) Math.floor(player.getX());
            coordZ = (int) Math.floor(player.getZ());
        }

        int footY = mapY + mapH - Math.round(24 * s);
        g.pose().pushPose();
        float cScale = 0.92F * s;
        g.pose().translate(mapX + Math.round(12 * s), footY, 0);
        g.pose().scale(cScale, cScale, 1.0F);
        g.drawString(this.font, SaoFont.hdText("X " + coordX + "  Z " + coordZ), 0, 0, 0xFFF8FAFC, true);
        g.pose().popPose();

        String hint = "Drag: pan · Scroll: zoom · Right click: pin · Left click: follow/stop";
        float hintScale = 0.78F * s;
        int hintW = Math.round(this.font.width(SaoFont.hdText(hint)) * hintScale);
        g.pose().pushPose();
        g.pose().translate(mapX + mapW - hintW - Math.round(12 * s), footY + Math.round(2 * s), 0);
        g.pose().scale(hintScale, hintScale, 1.0F);
        g.drawString(this.font, SaoFont.hdText(hint), 0, 0, 0xFFE2E8F0, true);
        g.pose().popPose();

        g.pose().popPose();
    }

    private void drawHeaderButton(GuiGraphics g, int x, int y, int w, int h, String label,
                                  int baseCol, int hoverCol, double pmx, double pmy, float s) {
        boolean hov = pmx >= x && pmx <= x + w && pmy >= y && pmy <= y + h;
        g.fill(x, y, x + w, y + h, hov ? hoverCol : baseCol);
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.hdText(label), x, y, w, h, Math.round(6 * s), 0xFF1A1F26, false);
    }

    public static void drawPlayerArrow(GuiGraphics g, int cx, int cy, float yawDeg, int radius) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(yawDeg));
        for (int dy = -radius; dy <= radius / 2; dy++) {
            float t = (float) (dy + radius) / Math.max(1.0F, radius * 1.5F);
            int halfW = Math.max(1, Math.round(t * radius * 0.72F));
            g.fill(-halfW - 1, dy, halfW + 1, dy + 1, 0xFFFFFFFF);
            g.fill(-halfW, dy, halfW, dy + 1, 0xFFF59E0B);
        }
        g.pose().popPose();
    }

    private int worldToScreenX(double wx, int mapX, int mapW) {
        double dCells = (wx - centerX) / SaoFieldMapData.CELL_BLOCKS;
        double px = TEX_W * 0.5 + dCells * zoom;
        return mapX + (int) Math.round((px / TEX_W) * mapW);
    }

    private int worldToScreenY(double wz, int mapY, int mapH) {
        double dCells = (wz - centerZ) / SaoFieldMapData.CELL_BLOCKS;
        double py = TEX_H * 0.5 + dCells * zoom;
        return mapY + (int) Math.round((py / TEX_H) * mapH);
    }

    private double screenToWorldX(double sx, int mapX, int mapW) {
        double texPx = ((sx - mapX) / Math.max(1.0, mapW)) * TEX_W;
        double dCells = (texPx - TEX_W * 0.5) / zoom;
        return centerX + dCells * SaoFieldMapData.CELL_BLOCKS;
    }

    private double screenToWorldZ(double sy, int mapY, int mapH) {
        double texPy = ((sy - mapY) / Math.max(1.0, mapH)) * TEX_H;
        double dCells = (texPy - TEX_H * 0.5) / zoom;
        return centerZ + dCells * SaoFieldMapData.CELL_BLOCKS;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.minecraft == null || this.minecraft.player == null) return false;
        double guiScale = Math.max(1.0, this.minecraft.getWindow().getGuiScale());
        int physW = (int) Math.round(this.width * guiScale);
        int physH = (int) Math.round(this.height * guiScale);
        float s = Math.max(0.65F, Math.min(1.6F, physH / 1080.0F));
        double pmx = mouseX * guiScale;
        double pmy = mouseY * guiScale;

        int frameW = Math.round(physW * 0.72F);
        int frameH = Math.round(physH * 0.78F);
        int fx = (physW - frameW) / 2;
        int fy = Math.round(physH * 0.11F);
        int headerH = Math.round(44 * s);
        int border = Math.max(3, Math.round(4 * s));
        int mapX = fx + border;
        int mapY = fy + headerH;
        int mapW = frameW - border * 2;
        int mapH = frameH - headerH - border;

        int btnH = Math.round(28 * s);
        int btnY = fy + (headerH - btnH) / 2;
        int btnW = Math.round(108 * s);
        int btnGap = Math.round(10 * s);
        int centerBtnX = fx + frameW - border - btnW - Math.round(8 * s);
        int pinBtnX = centerBtnX - btnW - btnGap;
        int wpBtnX = pinBtnX - btnW - btnGap;

        if (button == 0 && pmy >= btnY && pmy <= btnY + btnH) {
            if (pmx >= centerBtnX && pmx <= centerBtnX + btnW) {
                centerX = this.minecraft.player.getX();
                centerZ = this.minecraft.player.getZ();
                saveView();
                dirty = true;
                playClick();
                return true;
            }
            if (pmx >= pinBtnX && pmx <= pinBtnX + btnW) {
                SaoFieldMapData.toggleMiniMap();
                playClick();
                return true;
            }
            if (pmx >= wpBtnX && pmx <= wpBtnX + btnW) {
                showWaypoints = !showWaypoints;
                playClick();
                return true;
            }
        }

        if (pmx >= mapX && pmx <= mapX + mapW && pmy >= mapY && pmy <= mapY + mapH) {
            if (button == 1) {
                int wx = (int) Math.floor(screenToWorldX(pmx, mapX, mapW));
                int wz = (int) Math.floor(screenToWorldZ(pmy, mapY, mapH));
                SaoFieldMapData.addOrToggleWaypoint(wx, wz);
                playClick();
                return true;
            }
            if (button == 0) {
                if (showWaypoints) {
                    for (SaoFieldMapData.Waypoint wp : SaoFieldMapData.WAYPOINTS) {
                        int sx = worldToScreenX(wp.x, mapX, mapW);
                        int sz = worldToScreenY(wp.z, mapY, mapH);
                        if (Math.hypot(pmx - sx, pmy - sz) <= Math.round(16 * s)) {
                            SaoFieldMapData.followedWaypoint = (SaoFieldMapData.followedWaypoint == wp) ? null : wp;
                            playClick();
                            return true;
                        }
                    }
                }
                dragging = true;
                lastDragX = pmx;
                lastDragY = pmy;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging && button == 0 && this.minecraft != null) {
            double guiScale = Math.max(1.0, this.minecraft.getWindow().getGuiScale());
            int physW = (int) Math.round(this.width * guiScale);
            int physH = (int) Math.round(this.height * guiScale);
            double pmx = mouseX * guiScale;
            double pmy = mouseY * guiScale;

            int frameW = Math.round(physW * 0.72F);
            int frameH = Math.round(physH * 0.78F);
            double dxPx = pmx - lastDragX;
            double dyPx = pmy - lastDragY;
            lastDragX = pmx;
            lastDragY = pmy;

            centerX -= (dxPx / Math.max(1.0, frameW)) * (TEX_W / zoom) * SaoFieldMapData.CELL_BLOCKS;
            centerZ -= (dyPx / Math.max(1.0, frameH)) * (TEX_H / zoom) * SaoFieldMapData.CELL_BLOCKS;
            saveView();
            dirty = true;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        zoom = Mth.clamp(zoom * (scrollY > 0 ? 1.18F : 0.85F), 0.12F, 6.0F);
        saveView();
        dirty = true;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (com.aincrad.ui.SaoUiFabricClient.FULL_MAP_KEY.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void playClick() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SaoUiSounds.SAO_MENU_CLICK, 1.05F, 0.65F));
        }
    }
}
