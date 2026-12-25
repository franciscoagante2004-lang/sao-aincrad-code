package com.aincrad.combat.client;

import com.aincrad.combat.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * 100% Original Sword Art Online: Aincrad Title Screen.
 * Renders the full-screen atmospheric Aincrad Floating Castle wallpaper at native 1:1 physical resolution
 * with sleek frosted-glass SAO navigation bars (Singleplayer, Multiplayer, Options, Quit).
 */
public class SaoTitleScreen extends Screen {

    private static final String[] BUTTONS = {
            "SINGLEPLAYER",
            "MULTIPLAYER",
            "OPTIONS",
            "LOGOUT"
    };
    private static final String[] SUBLABELS = {
            "Entrar em Aincrad (Offline)",
            "Ligar a um servidor",
            "Gráficos, shaders e controlos",
            "Sair do NerveGear"
    };

    private int hoveredIdx = -1;
    private long openedAtMs;

    public SaoTitleScreen() {
        super(Component.literal("Sword Art Online: Aincrad"));
        this.openedAtMs = System.currentTimeMillis();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft == null) return;
        double guiScale = Math.max(1.0, this.minecraft.getWindow().getGuiScale());
        int physW = (int) Math.round(this.width * guiScale);
        int physH = (int) Math.round(this.height * guiScale);
        float s = Math.max(0.65F, Math.min(1.6F, physH / 1080.0F));
        double pmx = mouseX * guiScale;
        double pmy = mouseY * guiScale;

        float t = (System.currentTimeMillis() - openedAtMs) / 1000.0F;
        float intro = Mth.clamp(t / 0.50F, 0.0F, 1.0F);
        float ease = 1.0F - (1.0F - intro) * (1.0F - intro) * (1.0F - intro);

        // Full-screen atmospheric Aincrad Floating Castle wallpaper
        SaoAincradBackdrop.renderBackdrop(g, 0.14F);

        g.pose().pushPose();
        g.pose().scale((float) (1.0 / guiScale), (float) (1.0 / guiScale), 1.0F);

        // Subtle left-side atmospheric gradient so the SAO vertical menu floats cleanly beside Aincrad
        g.fillGradient(0, 0, Math.round(physW * 0.42F), physH, 0x88040A14, 0x00040A14);
        // Bottom dark vignette
        g.fillGradient(0, Math.round(physH * 0.82F), physW, physH, 0x00040A14, 0xBB040A14);

        int leftX = Math.round(physW * 0.065F);
        int titleY = Math.round(physH * 0.14F);

        // SAO: Aincrad Title Block (top-left, keeping Aincrad castle unobstructed in the center!)
        g.pose().pushPose();
        float mainScale = 2.4F * s;
        g.pose().translate(leftX, titleY, 0);
        g.pose().scale(mainScale, mainScale, 1.0F);
        g.drawString(this.font, SaoFont.hdText("SWORD ART ONLINE"), 0, 0, 0xFFF8FAFC, false);
        g.pose().popPose();

        g.pose().pushPose();
        float subTitleScale = 1.15F * s;
        g.pose().translate(leftX + Math.round(2 * s), titleY + Math.round(48 * s), 0);
        g.pose().scale(subTitleScale, subTitleScale, 1.0F);
        g.drawString(this.font, SaoFont.hdText("AINCRAD  ·  FLOOR 1"), 0, 0, 0xFF67E8F9, false);
        g.pose().popPose();

        // Sleek glowing divider under title
        int divW = Math.round(330 * s * ease);
        g.fill(leftX, titleY + Math.round(74 * s), leftX + divW, titleY + Math.round(76 * s), 0xAA67E8F9);

        // Sleek Frosted-Glass SAO Menu Bars
        int btnW = Math.round(350 * s);
        int btnH = Math.round(66 * s);
        int gap = Math.round(14 * s);
        int startY = titleY + Math.round(110 * s);
        hoveredIdx = -1;

        for (int i = 0; i < BUTTONS.length; i++) {
            int bx = leftX - Math.round((1.0F - ease) * (40 + i * 16) * s);
            int by = startY + i * (btnH + gap);
            boolean hovered = pmx >= bx && pmx <= bx + btnW && pmy >= by && pmy <= by + btnH;
            if (hovered) hoveredIdx = i;

            int bgCol = hovered ? 0xE6E59B28 : 0xB80E1828;
            int borderCol = hovered ? 0xFFFDE68A : 0x6667E8F9;
            int accentBar = hovered ? 0xFFFFFFFF : 0xFF38D6FF;
            int titleCol = hovered ? 0xFFFFFFFF : 0xFFF1F5F9;
            int subCol = hovered ? 0xFFFEF3C7 : 0xFF94A3B8;

            // Outer 1px hairline border + translucent panel
            g.fill(bx - 1, by - 1, bx + btnW + 1, by + btnH + 1, borderCol);
            g.fill(bx, by, bx + btnW, by + btnH, bgCol);
            // Left glowing vertical accent bar
            g.fill(bx, by, bx + Math.max(3, Math.round(5 * s)), by + btnH, accentBar);

            // Crisp SAO title text (centered vertically in upper half of box)
            g.pose().pushPose();
            float bScale = 1.25F * s;
            g.pose().translate(bx + Math.round(22 * s), by + Math.round(15 * s), 0);
            g.pose().scale(bScale, bScale, 1.0F);
            g.drawString(this.font, SaoFont.hdText(BUTTONS[i]), 0, 0, titleCol, false);
            g.pose().popPose();

            // Crisp SAO subtitle text (centered vertically in lower half of box)
            g.pose().pushPose();
            float sScale = 0.80F * s;
            g.pose().translate(bx + Math.round(22 * s), by + Math.round(41 * s), 0);
            g.pose().scale(sScale, sScale, 1.0F);
            g.drawString(this.font, SaoFont.hdText(SUBLABELS[i]), 0, 0, subCol, false);
            g.pose().popPose();
        }

        // Sleek bottom hairline + footer info
        int marginX = Math.round(physW * 0.062F);
        int footY = Math.round(physH * 0.935F);
        g.fill(marginX, footY - Math.round(10 * s), physW - marginX, footY - Math.round(9 * s), 0x33CBD5E1);

        g.pose().pushPose();
        float fScale = 0.82F * s;
        g.pose().translate(marginX, footY, 0);
        g.pose().scale(fScale, fScale, 1.0F);
        g.drawString(this.font, SaoFont.hdText("SAO: Aincrad  ·  Fabric 1.21.4"), 0, 0, 0xAA94A3B8, false);
        g.pose().popPose();

        String rightTag = "NerveGear Link Ready";
        int rw = Math.round(this.font.width(SaoFont.hdText(rightTag)) * fScale);
        g.pose().pushPose();
        g.pose().translate(physW - marginX - rw, footY, 0);
        g.pose().scale(fScale, fScale, 1.0F);
        g.drawString(this.font, SaoFont.hdText(rightTag), 0, 0, 0xCC67E8F9, false);
        g.pose().popPose();

        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || hoveredIdx < 0 || this.minecraft == null) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        this.minecraft.getSoundManager().play(
                SimpleSoundInstance.forUI(com.aincrad.ui.SaoUiSounds.SAO_MENU_CLICK, 1.0F, 0.75F));

        switch (hoveredIdx) {
            case 0 -> this.minecraft.setScreen(new SelectWorldScreen(this));
            case 1 -> this.minecraft.setScreen(new JoinMultiplayerScreen(this));
            case 2 -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options));
            case 3 -> this.minecraft.stop();
        }
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
