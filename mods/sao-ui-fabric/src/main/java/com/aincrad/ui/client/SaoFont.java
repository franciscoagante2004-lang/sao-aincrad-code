package com.aincrad.ui.client;

import com.aincrad.ui.SaoUiFabricMod;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

public final class SaoFont {
    private static final ResourceLocation FONT_NORMAL = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao");
    private static final ResourceLocation FONT_HD = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao_hd");
    private static final ResourceLocation FONT_HUD_NAME = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao_hud_name");
    private static final ResourceLocation FONT_HUD_STAT = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao_hud_stat");
    private static final ResourceLocation FONT_HUD = ResourceLocation.fromNamespaceAndPath(SaoUiFabricMod.MOD_ID, "sao_hud");

    private SaoFont() {}

    public static MutableComponent text(String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(FONT_NORMAL));
    }

    public static MutableComponent hudText(String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(FONT_HUD).withBold(true));
    }

    public static MutableComponent hdText(String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(FONT_HD));
    }

    public static MutableComponent hudNameText(String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(FONT_HUD_NAME));
    }

    public static MutableComponent hudStatText(String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(FONT_HUD_STAT));
    }

    public static void drawCenteredFitted(GuiGraphics g, Font font, Component comp,
                                          int boxX, int boxY, int boxW, int boxH, int padX, int color, boolean shadow) {
        int rawW = Math.max(1, font.width(comp));
        int maxW = Math.max(8, boxW - padX * 2);
        float scale = rawW > maxW ? (maxW / (float) rawW) : 1.0F;
        float drawW = rawW * scale;
        float drawH = 9.0F * scale;
        int dx = Math.round(boxX + (boxW - drawW) * 0.5F);
        int dy = Math.round(boxY + (boxH - drawH) * 0.5F);
        if (Math.abs(scale - 1.0F) < 0.002F) {
            g.drawString(font, comp, dx, dy, color, shadow);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(dx, dy, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, comp, 0, 0, color, shadow);
        g.pose().popPose();
    }

    public static void drawFitted(GuiGraphics g, Font font, Component comp, int x, int y, int maxW, int color, boolean shadow) {
        int rawW = Math.max(1, font.width(comp));
        float scale = rawW > maxW ? (maxW / (float) rawW) : 1.0F;
        g.pose().pushPose();
        g.pose().translate(x, y, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(font, comp, 0, 0, color, shadow);
        g.pose().popPose();
    }
}
