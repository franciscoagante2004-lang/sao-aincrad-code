package com.aincrad.ui.client;

import com.aincrad.combat.client.ClientStatsCache;
import com.aincrad.combat.client.SaoUiLayoutConfig;
import com.aincrad.ui.SaoUiFabricMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Authentic HD Vector-Smooth SAO HUD Overlay for Forge 1.20.1:
 * - Dynamic ALL-CAPS name plate snug against the stepped HD SAO HP bar
 * - HD smooth slanted amber XP bar + cyan Stamina bar (synced with Epic Fight stamina when present, no "ST" label)
 * - Clean HD stat plates ([ HP / MAX ] [ LV: X ]) with ZERO outline
 */
public final class SaoHudOverlay {
    public static final SaoHudOverlay INSTANCE = new SaoHudOverlay();
    public static boolean editorPreviewMode = false;

    private static final ResourceLocation HUD_PLUS       = id("textures/gui/sao/hud_plus.png");
    private static final ResourceLocation HUD_LEFT_TAB   = id("textures/gui/sao/hud_left_tab.png");
    private static final ResourceLocation HUD_BAR_BG     = id("textures/gui/sao/hud_bar_bg.png");
    private static final ResourceLocation HUD_HP_TRACK   = id("textures/gui/sao/hud_hp_track.png");
    private static final ResourceLocation HUD_HP_GREEN   = id("textures/gui/sao/hud_hp_green.png");
    private static final ResourceLocation HUD_HP_YELLOW  = id("textures/gui/sao/hud_hp_yellow.png");
    private static final ResourceLocation HUD_HP_RED     = id("textures/gui/sao/hud_hp_red.png");
    private static final ResourceLocation HUD_SUB_TRACK  = id("textures/gui/sao/hud_sub_track.png");
    private static final ResourceLocation HUD_XP_FILL    = id("textures/gui/sao/hud_xp_fill.png");
    private static final ResourceLocation HUD_ST_FILL    = id("textures/gui/sao/hud_st_fill.png");
    private static final ResourceLocation HUD_ST_LOW      = id("textures/gui/sao/hud_st_low.png");
    private static final ResourceLocation HUD_STAT_LEFT         = id("textures/gui/sao/hud_stat_left.png");
    private static final ResourceLocation HUD_STAT_RIGHT        = id("textures/gui/sao/hud_stat_right.png");
    private static final ResourceLocation HUD_BAR_RIGHT_CUTOUT  = id("textures/gui/sao/hud_bar_right_cutout.png");

    private static float displayedHpRatio = 1.0F;
    private static float displayedStamRatio = 1.0F;

    // Optional reflection bridge to read Epic Fight's live player stamina cleanly!
    private static boolean efChecked = false;
    private static Method efGetPatchMethod = null;
    private static Method efGetStaminaMethod = null;
    private static Method efGetMaxStaminaMethod = null;

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, path);
    }

    public static void renderHud(GuiGraphics g, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        INSTANCE.render(g, partialTick, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    public void render(GuiGraphics g, float partialTick, int screenW, int screenH) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || (mc.options.hideGui && !editorPreviewMode)) return;
        Font font = mc.font;

        SaoUiLayoutConfig.pushTransform(g, SaoUiLayoutConfig.ID_HP, screenW, screenH);
        int x = 14;
        int y = 10;

        float gs = Math.max(1.0F, (float) mc.getWindow().getGuiScale());
        float invGs = 1.0F / gs;

        String rawName = ClientStatsCache.getDisplayName(player.getName().getString());
        String nameText = (rawName.isEmpty() ? "PLAYER" : rawName).toUpperCase(Locale.ROOT);
        var nameComp = SaoFont.hudNameText(nameText);
        int panelH = 28;
        int by = y + 4;
        int hpDrawH = 14;
        // Natural, crisp SAOUITT-Bold size + tight compact background width around name & numbers!
        float squareAspectX = 1.0F;
        float nameBaseCapH = 24.0F; // visual cap height of 36px sao_hud_name in physical pixels
        float nameScaleY = (hpDrawH * gs * 0.48F) / nameBaseCapH;
        float nameScaleX = nameScaleY * squareAspectX;
        int exactNameW = Math.max(16, Math.round(font.width(nameComp) * nameScaleX * invGs));
        int tabX = x + 6;
        int mainStartX = tabX + 16;
        // Tight symmetric padding so the bar background is compact around the name (still grows for long names)
        int namePad = 4;
        int barX = mainStartX + namePad + exactNameW + namePad;
        int barW = 204;
        int notchX = barX + (int) (barW * 0.54F);
        int mainEndX = barX + barW + 16;
        int bx = barX;

        // Precompute separate compact stat plates with tight background width: [ HP / MAX ] | [ LV: X ]
        var hpComp = SaoFont.hudStatText((int) Math.ceil(player.getHealth()) + " / " + (int) player.getMaxHealth());
        var lvComp = SaoFont.hudStatText("LV: " + Math.max(1, player.experienceLevel + 1));
        int subH = 15;
        float statBaseCapH = 16.0F; // visual cap height of 24px sao_hud_stat in physical pixels
        float statScaleY = (subH * gs * 0.42F) / statBaseCapH;
        float statScaleX = statScaleY * squareAspectX;
        int statPad = 4;
        int exactHpW = Math.max(20, Math.round(font.width(hpComp) * statScaleX * invGs));
        int exactLvW = Math.max(14, Math.round(font.width(lvComp) * statScaleX * invGs));
        int hpBoxW = exactHpW + statPad * 2;
        int lvBoxW = exactLvW + statPad * 2;
        int statGap = 2;
        int subX = barX + 122;
        int subY = y + 20;

        // 1. Left warm-grey translucent tab + crisp white rounded '+' badge (lower opacity glass)
        float bgR = 0.84F, bgG = 0.82F, bgB = 0.80F, bgA = 0.68F;
        SaoTextureHelper.blitSmoothTinted(g, HUD_LEFT_TAB, tabX, y, 14, panelH, bgR, bgG, bgB, bgA);
        SaoTextureHelper.blitSmooth(g, HUD_PLUS, x - 1, y + 6, 16, 16);

        // 2. Main bar: seamless left name section + right 220px section with concentric curved cutout around [ HP / MAX | LV: X ]!
        int leftSecW = barX - mainStartX;
        SaoTextureHelper.blitSmoothSubTinted(g, HUD_BAR_BG, mainStartX, y, leftSecW, panelH,
                0.0F, 0.0F, 128, 256, bgR, bgG, bgB, bgA);
        SaoTextureHelper.blitSmoothTinted(g, HUD_BAR_RIGHT_CUTOUT, barX, y, barW + 16, panelH, bgR, bgG, bgB, bgA);

        // Player Name â€” ALL CAPS, square proportions, exact HP bar height, centered vertically with HP bar!
        int nameZoneW = barX - mainStartX;
        drawHudNativeCentered(g, font, nameComp, mainStartX, by, nameZoneW, hpDrawH, nameBaseCapH, nameScaleX, nameScaleY, gs, invGs, 0xFFFFFFFF);

        // 3. HD Vector-Smooth Stepped SAO HP Bar
        float targetHp = Mth.clamp(player.getHealth() / Math.max(1.0F, player.getMaxHealth()), 0.0F, 1.0F);
        displayedHpRatio = Mth.lerp(0.18F, displayedHpRatio, targetHp);

        float targetStam = queryEpicFightStaminaRatio(player);
        displayedStamRatio = Mth.lerp(0.22F, displayedStamRatio, targetStam);

        float xpRatio = Mth.clamp(player.experienceProgress, 0.0F, 1.0F);

        ResourceLocation hpFillTex = targetHp > 0.5F ? HUD_HP_GREEN : (targetHp > 0.22F ? HUD_HP_YELLOW : HUD_HP_RED);

        SaoTextureHelper.blitSmooth(g, HUD_HP_TRACK, bx, by, barW, hpDrawH);
        int fillW = Math.round(barW * displayedHpRatio);
        if (fillW > 0) {
            g.enableScissor(bx, by, bx + fillW, by + hpDrawH);
            SaoTextureHelper.blitSmooth(g, hpFillTex, bx, by, barW, hpDrawH);
            g.disableScissor();
        }

        // 4. Lower-Left HD Vector-Smooth Slanted XP Bar (Amber) & Stamina Bar (Cyan, no "ST" label!)
        int subBarW = Math.max(76, (notchX - barX) - 6);
        int subBarH = 7;
        int xpY = by + hpDrawH + 2;
        int stY = y + panelH + 2;
        drawSmoothSubBar(g, bx, xpY, subBarW, subBarH, xpRatio, HUD_XP_FILL);
        drawSmoothSubBar(g, bx, stY, subBarW, subBarH, displayedStamRatio,
                targetStam < 0.28F ? HUD_ST_LOW : HUD_ST_FILL);

        // 5. Lower-Right Two Separate Borderless Plates with STRAIGHT inner divider & rounded outer corners: [ HP / MAX ] | [ LV: X ]
        SaoTextureHelper.blitSmoothTinted(g, HUD_STAT_LEFT, subX, subY, hpBoxW, subH, bgR, bgG, bgB, bgA);
        SaoTextureHelper.blitSmoothTinted(g, HUD_STAT_RIGHT, subX + hpBoxW + statGap, subY, lvBoxW, subH, bgR, bgG, bgB, bgA);

        drawHudNativeCentered(g, font, hpComp, subX, subY, hpBoxW, subH, statBaseCapH, statScaleX, statScaleY, gs, invGs, 0xFFFFFFFF);
        drawHudNativeCentered(g, font, lvComp, subX + hpBoxW + statGap, subY, lvBoxW, subH, statBaseCapH, statScaleX, statScaleY, gs, invGs, 0xFFFFFFFF);

        if (targetHp <= 0.22F && ((System.currentTimeMillis() / 320L) % 2L == 0L)) {
            g.drawString(font, SaoFont.text("CRITICAL HP"), mainStartX + 4, stY + 10, 0xFFFF3B5C, false);
        } else {
            var engState = com.aincrad.engine.skill.SaoEntityState.get(player);
            int cTicks = Math.max(engState.combatTicks, engState.clientCombatTicks);
            if (cTicks > 0) {
                float secLeft = cTicks / 20.0F;
                String msg = String.format(Locale.ROOT, "BATTLE MODE  %.1fs", secLeft);
                g.drawString(font, SaoFont.text(msg), mainStartX + 4, stY + 10, 0xFFFF8C38, true);
            } else if (player.getHealth() < player.getMaxHealth()) {
                g.drawString(font, SaoFont.text("OUT OF BATTLE  +HP"), mainStartX + 4, stY + 10, 0xFF4ADE80, true);
            } else {
                g.drawString(font, SaoFont.text("OUT OF BATTLE"), mainStartX + 4, stY + 10, 0xFF94A3B8, true);
            }
        }
        SaoUiLayoutConfig.popTransform(g);
    }

    private static void drawHudNativeCentered(GuiGraphics g, Font font, net.minecraft.network.chat.Component comp,
                                              int boxX, int boxY, int boxW, int boxH, float baseCapH,
                                              float scaleX, float scaleY, float gs, float invGs, int color) {
        float pW = boxW * gs;
        float pH = boxH * gs;
        int tw = Math.max(1, font.width(comp));
        float maxW = Math.max(12.0F, pW - 8.0F);
        float fit = (tw * scaleX > maxW) ? (maxW / (tw * scaleX)) : 1.0F;
        float sx = scaleX * fit;
        float sy = scaleY * fit;
        int px = Math.round((pW - tw * sx) * 0.5F);
        int py = Math.round((pH - baseCapH * sy) * 0.5F);
        g.pose().pushPose();
        g.pose().translate(boxX, boxY, 0.0F);
        g.pose().scale(invGs, invGs, 1.0F);
        g.pose().translate(px, py, 0.0F);
        g.pose().scale(sx, sy, 1.0F);
        g.drawString(font, comp, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void drawSmoothSubBar(GuiGraphics g, int x, int y, int w, int h, float ratio, ResourceLocation fillTex) {
        SaoTextureHelper.blitSmooth(g, HUD_SUB_TRACK, x, y, w, h);
        int fillW = Math.round(Mth.clamp(ratio, 0.0F, 1.0F) * w);
        if (fillW > 0) {
            g.enableScissor(x, y, x + fillW, y + h);
            SaoTextureHelper.blitSmooth(g, fillTex, x, y, w, h);
            g.disableScissor();
        }
    }

    public static float getClientStamina() {
        Player player = Minecraft.getInstance().player;
        if (player == null) return 0.0F;
        return com.aincrad.engine.skill.SaoEntityState.get(player).stamina;
    }

    private static float queryEpicFightStaminaRatio(Player player) {
        var st = com.aincrad.engine.skill.SaoEntityState.get(player);
        return Mth.clamp(st.stamina / Math.max(0.01F, st.maxStamina), 0.0F, 1.0F);
    }
}
