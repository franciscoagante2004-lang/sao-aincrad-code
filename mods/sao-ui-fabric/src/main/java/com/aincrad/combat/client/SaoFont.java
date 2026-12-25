package com.aincrad.combat.client;

import com.aincrad.combat.AincradCombatMod;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

/**
 * Provides the bundled TrueType SAO UI fonts:
 * - `aincradcombat:sao`    (GUI-scaled screens & HUD)
 * - `aincradcombat:sao_hd` (Native 1:1 physical monitor pixel rendering at 21px with 4x FreeType oversample!)
 */
public final class SaoFont {
    private SaoFont() {}

    public static final ResourceLocation FONT_ID =
            ResourceLocation.fromNamespaceAndPath(AincradCombatMod.MOD_ID, "sao");
    public static final Style STYLE = Style.EMPTY.withFont(FONT_ID);

    public static final ResourceLocation FONT_HD_ID =
            ResourceLocation.fromNamespaceAndPath(AincradCombatMod.MOD_ID, "sao_hd");
    public static final Style STYLE_HD = Style.EMPTY.withFont(FONT_HD_ID);

    public static final ResourceLocation FONT_SM_ID =
            ResourceLocation.fromNamespaceAndPath(AincradCombatMod.MOD_ID, "sao_sm");
    public static final Style STYLE_SM = Style.EMPTY.withFont(FONT_SM_ID);

    private static float nudgeX = 0.0F;
    private static float nudgeY = 0.0F;
    private static float nudgeScale = 1.0F;

    public static void setActiveTextNudge(float ox, float oy, float scale) {
        nudgeX = ox;
        nudgeY = oy;
        nudgeScale = Math.max(0.5F, Math.min(1.8F, scale));
    }

    public static void clearTextNudge() {
        nudgeX = 0.0F;
        nudgeY = 0.0F;
        nudgeScale = 1.0F;
    }

    public static MutableComponent text(String s) {
        return Component.literal(s).withStyle(STYLE);
    }

    public static MutableComponent hdText(String s) {
        return Component.literal(s).withStyle(STYLE_HD);
    }

    public static MutableComponent smText(String s) {
        return Component.literal(s).withStyle(STYLE_SM);
    }

    /**
     * Draws text left-aligned, automatically scaling down smoothly if its pixel width exceeds maxW
     * so text NEVER overflows outside its box!
     */
    public static void drawFitted(GuiGraphics g, Font font, Component comp, int x, int y, int maxW, int color, boolean shadow) {
        int w = font.width(comp);
        float scale = nudgeScale;
        if (w * scale > maxW && maxW > 4) {
            scale = (float) maxW / (float) w;
        }
        int ix = Math.round(x + nudgeX);
        int iy = Math.round(y + nudgeY + (font.lineHeight * (1.0F - scale)) * 0.5F);
        if (Math.abs(scale - 1.0F) < 0.002F) {
            g.drawString(font, comp, ix, iy, color, shadow);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(ix, iy, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, comp, 0, 0, color, shadow);
        g.pose().popPose();
    }

    /**
     * Draws text centered inside [boxX, boxX + boxW] and vertically centered in [boxY, boxY + boxH],
     * automatically scaling down if wider than (boxW - padX * 2) so it NEVER overflows its box!
     * Accounts for `sao_hd` (20px TTF) ascending higher above Minecraft's baseline than vanilla 8px font!
     */
    public static void drawCenteredFitted(GuiGraphics g, Font font, Component comp,
                                          int boxX, int boxY, int boxW, int boxH, int padX, int color, boolean shadow) {
        int w = font.width(comp);
        int availW = Math.max(8, boxW - padX * 2);
        boolean isHd = FONT_HD_ID.equals(comp.getStyle().getFont());
        float scale = nudgeScale;
        // Also fit vertically if HD font is taller than the box!
        float visualH = isHd ? 17.0F : 9.0F;
        if (visualH * scale > boxH - 4 && boxH > 8) {
            scale = Math.min(scale, (boxH - 4.0F) / visualH);
        }
        if (w * scale > availW) {
            scale = (float) availW / (float) w;
        }
        float drawW = w * scale;
        int dx = Math.round(boxX + (boxW - drawW) * 0.5F + nudgeX);
        float glyphH = isHd ? 11.0F : font.lineHeight;
        int dy = Math.round(boxY + (boxH - glyphH * scale) * 0.5F + nudgeY);
        g.pose().pushPose();
        g.pose().translate(dx, dy, 0);
        if (Math.abs(scale - 1.0F) > 0.002F) {
            g.pose().scale(scale, scale, 1.0F);
        }
        g.drawString(font, comp, 0, 0, color, shadow);
        g.pose().popPose();
    }
}
