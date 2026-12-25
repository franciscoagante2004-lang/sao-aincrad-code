package com.aincrad.combat.client;

import com.aincrad.combat.AincradCombatMod;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Shared Full-Screen SAO: Aincrad Atmospheric Backdrop & Loading Screen Renderer.
 * Replaces ALL vanilla Minecraft dirt, panorama, Mojang red splash, chunk-square,
 * connecting, saving, and generic menu backgrounds with the floating castle of Aincrad,
 * rotating cyan SAO spinner ring, and sleek full-width bottom progress line at native 1:1 resolution.
 */
public final class SaoAincradBackdrop {
    private SaoAincradBackdrop() {}

    public static final ResourceLocation BG_TEX =
            ResourceLocation.fromNamespaceAndPath(AincradCombatMod.MOD_ID, "textures/gui/sao/aincrad_loading_bg.png");
    public static final ResourceLocation SPINNER_OUTER =
            ResourceLocation.fromNamespaceAndPath(AincradCombatMod.MOD_ID, "textures/gui/sao/sao_spinner_outer.png");
    public static final ResourceLocation SPINNER_INNER =
            ResourceLocation.fromNamespaceAndPath(AincradCombatMod.MOD_ID, "textures/gui/sao/sao_spinner_inner.png");

    private static final float BG_ASPECT = 16.0F / 9.0F;
    private static final long EPOCH_MS = System.currentTimeMillis();

    /**
     * Renders the full-screen 16:9 Aincrad floating castle wallpaper with aspect-preserving cover fit,
     * gentle cinematic breathing zoom, drifting cyan/white mist motes, and optional dark scrim.
     */
    public static void renderBackdrop(GuiGraphics g, float darkenAlpha) {
        Minecraft mc = Minecraft.getInstance();
        int guiW = g.guiWidth();
        int guiH = g.guiHeight();
        double guiScale = Math.max(1.0, mc.getWindow().getGuiScale());
        int physW = (int) Math.round(guiW * guiScale);
        int physH = (int) Math.round(guiH * guiScale);

        float t = (System.currentTimeMillis() - EPOCH_MS) / 1000.0F;

        g.pose().pushPose();
        g.pose().scale((float) (1.0 / guiScale), (float) (1.0 / guiScale), 1.0F);

        // Fallback deep Aincrad night sky color in case texture hasn't uploaded yet
        g.fill(0, 0, physW, physH, 0xFF07111F);

        // Aspect-preserving cover fit (static, crisp native resolution — no wobble/zoom)
        float screenAspect = (float) physW / Math.max(1.0F, physH);
        int drawW;
        int drawH;
        if (screenAspect >= BG_ASPECT) {
            drawW = physW;
            drawH = Math.round(physW / BG_ASPECT);
        } else {
            drawH = physH;
            drawW = Math.round(physH * BG_ASPECT);
        }
        int drawX = (physW - drawW) / 2;
        int drawY = (physH - drawH) / 2;

        try {
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            g.blit(net.minecraft.client.renderer.RenderType::guiTextured, BG_TEX, drawX, drawY, 0.0F, 0.0F, drawW, drawH, drawW, drawH);
        } catch (Throwable ignored) {
            // During very first frame of early startup before resource pack mounts
        }

        // Gentle drifting atmospheric mist & star motes
        for (int i = 0; i < 28; i++) {
            float seed = i * 41.3F + 7.1F;
            float px = ((seed * 23.7F + t * (10.0F + (i % 5) * 4.5F)) % (physW + 60)) - 30;
            float py = physH - (((seed * 13.9F + t * (14.0F + (i % 4) * 5.0F)) % (physH + 60)) - 30);
            int alpha = (int) (36 + 32 * Math.sin(t * 1.8F + i));
            int col = (Mth.clamp(alpha, 10, 90) << 24) | ((i % 3 == 0) ? 0x67E8F9 : 0xE2E8F0);
            int sz = (i % 4 == 0) ? 3 : 2;
            g.fill((int) px, (int) py, (int) px + sz, (int) py + sz, col);
        }

        // Optional dark frosted overlay for menus (World Select, Multiplayer, Options)
        if (darkenAlpha > 0.005F) {
            int a = Mth.clamp(Math.round(darkenAlpha * 255.0F), 0, 255);
            g.fill(0, 0, physW, physH, (a << 24) | 0x050B16);
        }

        g.pose().popPose();
    }

    /**
     * Renders the complete SAO Aincrad Loading Screen (matches the Aincrad floating castle +
     * bottom-left cyan rotating ring + crisp title + sleek full-width bottom bar + subtitle).
     *
     * @param progress 0.0..1.0 for determinate bar, or &lt; 0 for smooth indeterminate sweep.
     * @param safeNoFont true ONLY during early Mojang bootstrap before font shaders/glyphs are loaded.
     */
    public static void renderLoadingScreen(GuiGraphics g, String title, String subtitle, float progress, boolean safeNoFont) {
        Minecraft mc = Minecraft.getInstance();
        int guiW = g.guiWidth();
        int guiH = g.guiHeight();
        double guiScale = Math.max(1.0, mc.getWindow().getGuiScale());
        int physW = (int) Math.round(guiW * guiScale);
        int physH = (int) Math.round(guiH * guiScale);
        float s = Math.max(0.65F, Math.min(1.6F, physH / 1080.0F));
        float t = (System.currentTimeMillis() - EPOCH_MS) / 1000.0F;

        // 1. Full-screen Aincrad floating castle wallpaper
        renderBackdrop(g, 0.0F);

        g.pose().pushPose();
        g.pose().scale((float) (1.0 / guiScale), (float) (1.0 / guiScale), 1.0F);

        // 2. Subtle dark vignette along the bottom so the golden bar pops cleanly
        int vigTop = (int) (physH * 0.80F);
        g.fillGradient(0, vigTop, physW, physH, 0x00040912, 0xBB040912);

        // 3. Centered golden SAO Aincrad progress bar (matching reference screenshot)
        int barW = Math.round(physW * 0.42F);
        int barX = (physW - barW) / 2;
        int barY = Math.round(physH * 0.938F);
        int barH = Math.max(8, Math.round(10 * s));

        // Ornamental golden side wings / geometric tips
        int wing = Math.round(28 * s);
        int frameCol = 0xFFD4A359;
        int dimFrame = 0x889C7338;
        g.fill(barX - wing, barY + barH / 2, barX, barY + barH / 2 + 1, dimFrame);
        g.fill(barX + barW, barY + barH / 2, barX + barW + wing, barY + barH / 2 + 1, dimFrame);
        // Diamond end caps
        int cap = Math.max(4, barH / 2 + 2);
        for (int dy = -cap; dy <= cap; dy++) {
            int w = cap - Math.abs(dy);
            g.fill(barX - 8 - w, barY + barH / 2 + dy, barX - 8 + w + 1, barY + barH / 2 + dy + 1, 0x66D4A359);
            g.fill(barX + barW + 8 - w, barY + barH / 2 + dy, barX + barW + 8 + w + 1, barY + barH / 2 + dy + 1, 0x66D4A359);
        }

        // Outer golden border + dark semi-transparent track
        g.fill(barX - 2, barY - 2, barX + barW + 2, barY + barH + 2, dimFrame);
        g.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1, frameCol);
        g.fill(barX, barY, barX + barW, barY + barH, 0xCC12141A);

        int innerX = barX + 2;
        int innerY = barY + 2;
        int innerW = barW - 4;
        int innerH = Math.max(4, barH - 4);

        if (progress >= 0.0F) {
            float p = Mth.clamp(progress, 0.0F, 1.0F);
            int fillW = Math.round(innerW * p);
            if (fillW > 0) {
                g.fillGradient(innerX, innerY, innerX + fillW, innerY + innerH, 0xFFFEF3C7, 0xFFD99B43);
                int tipW = Math.min(fillW, Math.round(24 * s));
                g.fill(innerX + fillW - tipW, innerY - 1, innerX + fillW, innerY + innerH + 1, 0x99FDE68A);
                g.fill(innerX + fillW - Math.max(3, tipW / 4), innerY - 2, innerX + fillW, innerY + innerH + 2, 0xFFFFFFFF);
            }
        } else {
            float cycle = (t * 0.65F) % 1.4F;
            int segW = Math.round(innerW * 0.28F);
            int segStart = innerX + Math.round((cycle - 0.2F) * innerW);
            int drawStart = Math.max(innerX, segStart);
            int drawEnd = Math.min(innerX + innerW, segStart + segW);
            if (drawEnd > drawStart) {
                g.fillGradient(drawStart, innerY, drawEnd, innerY + innerH, 0xFFFEF3C7, 0xFFD99B43);
            }
        }

        // 4. Centered "LOADING... XX%" label above the golden bar
        if (!safeNoFont && mc.font != null) {
            Font font = mc.font;
            String label = (progress >= 0.0F)
                    ? "LOADING... " + Math.round(Mth.clamp(progress, 0.0F, 1.0F) * 100.0F) + "%"
                    : (title != null && !title.isEmpty() ? title.toUpperCase() : "LOADING...");
            float labelScale = 1.08F * s;
            int textW = Math.round(font.width(SaoFont.hdText(label)) * labelScale);
            g.pose().pushPose();
            g.pose().translate((physW - textW) / 2.0F, barY - Math.round(22 * s), 0);
            g.pose().scale(labelScale, labelScale, 1.0F);
            g.drawString(font, SaoFont.hdText(label), 0, 0, 0xFFFDE68A, false);
            g.pose().popPose();
        }

        g.pose().popPose();
    }
}
