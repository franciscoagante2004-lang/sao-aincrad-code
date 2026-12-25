package com.aincrad.combat.client;

import com.aincrad.combat.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Live In-Game SAO UI Layout Editor (opened with F8 or Settings -> SAO Options):
 * - Renders the 100% real Minecraft SAO HUD with live previews of every element (HP, Target, Combo/Flow,
 *   Skills, Quick-Slots, Zone/Col, Loot Toast, Floating Mini-Map).
 * - Left-drag to move, Mouse Scroll to scale (0.5x - 2.0x), Arrow keys for 1px precision (Shift = 10px),
 *   Right-click to show/hide, instant save to `config/aincrad_ui_layout.json`!
 */
public class SaoUiEditScreen extends Screen {

    private record BoxDef(String id, String label, int baseX, int baseY, int baseW, int baseH, float pivotX, float pivotY) {}

    private String selectedId = SaoUiLayoutConfig.ID_HP;
    private String draggingId = null;
    private double dragStartMouseX, dragStartMouseY;
    private float dragOrigOffX, dragOrigOffY;

    public SaoUiEditScreen() {
        super(Component.literal("SAO UI Layout Editor"));
        SaoUiLayoutConfig.ensureLoaded();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private List<BoxDef> buildBoxes() {
        int sw = this.width;
        int sh = this.height;
        List<BoxDef> list = new ArrayList<>();

        list.add(new BoxDef(SaoUiLayoutConfig.ID_HP, "Barra HP / Stamina / LV", 12, 8, 286, 62, 14, 10));
        list.add(new BoxDef(SaoUiLayoutConfig.ID_TARGET, "Alvo / Boss (Topo)", (sw - 196) / 2, 10, 196, 34, sw / 2.0F, 14));
        list.add(new BoxDef(SaoUiLayoutConfig.ID_COMBO, "Combo HITS & IN FLOW", sw - 122, sh / 2 - 46, 112, 68, sw - 14, sh / 2.0F - 14));
        int skillY = Math.max(sh / 2 + 32, sh - 76 - 42);
        list.add(new BoxDef(SaoUiLayoutConfig.ID_SKILLS, "Painel Sword Skills", sw - 178, skillY, 168, 76, sw - 10, skillY));
        list.add(new BoxDef(SaoUiLayoutConfig.ID_QUICKSLOTS, "4 Quick-Slots", (sw - 140) / 2, sh - 40, 140, 32, sw / 2.0F, sh - 10));
        list.add(new BoxDef(SaoUiLayoutConfig.ID_ZONE_COL, "Zona + COL", 10, sh - 32, 132, 26, 12, sh - 16));
        list.add(new BoxDef(SaoUiLayoutConfig.ID_LOOT, "Loot Toasts", sw - 138, sh - 36, 134, 26, sw - 10, sh - 14));
        list.add(new BoxDef(SaoUiLayoutConfig.ID_MINIMAP, "Mini-Mapa Flutuante", Math.round(sh * 0.23F), Math.round(sh * 0.35F), 92, 88, Math.round(sh * 0.24F), Math.round(sh * 0.36F)));
        return list;
    }

    private int[] getTransformedRect(BoxDef b) {
        SaoUiLayoutConfig.Entry e = SaoUiLayoutConfig.get(b.id);
        int x1 = Math.round(b.pivotX + e.offsetX + (b.baseX - b.pivotX) * e.scale);
        int y1 = Math.round(b.pivotY + e.offsetY + (b.baseY - b.pivotY) * e.scale);
        int w = Math.max(24, Math.round(b.baseW * e.scale));
        int h = Math.max(16, Math.round(b.baseH * e.scale));
        return new int[] { x1, y1, w, h };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Subtle dark veil so edit outlines stand out cleanly over the live Minecraft world
        g.fill(0, 0, this.width, this.height, 0x44050B16);

        // Render the 100% REAL HUD with preview elements enabled!
        com.aincrad.ui.client.SaoHudOverlay.editorPreviewMode = true;
        try {
            com.aincrad.ui.client.SaoHudOverlay.renderHud(g, 0.0F);
        } finally {
            com.aincrad.ui.client.SaoHudOverlay.editorPreviewMode = false;
        }

        // Draw interactive bounding boxes & labels
        List<BoxDef> boxes = buildBoxes();
        for (BoxDef b : boxes) {
            SaoUiLayoutConfig.Entry e = SaoUiLayoutConfig.get(b.id);
            int[] r = getTransformedRect(b);
            int x = r[0], y = r[1], w = r[2], h = r[3];
            boolean sel = b.id.equals(selectedId);
            boolean hov = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;

            int borderCol = !e.visible ? 0xAAEF4444 : (sel ? 0xFF38D6FF : (hov ? 0xFFF59E0B : 0x88CBD5E1));
            int fillCol = !e.visible ? 0x33EF4444 : (sel ? 0x2238D6FF : (hov ? 0x18F59E0B : 0x10FFFFFF));

            g.fill(x, y, x + w, y + h, fillCol);
            g.fill(x, y, x + w, y + 1, borderCol);
            g.fill(x, y + h - 1, x + w, y + h, borderCol);
            g.fill(x, y, x + 1, y + h, borderCol);
            g.fill(x + w - 1, y, x + w, y + h, borderCol);

            if (sel || hov || !e.visible) {
                String tag = b.label + (!e.visible ? " [OCULTO]" : String.format(" (%.2fx)", e.scale));
                var comp = SaoFont.text(tag);
                int tw = this.font.width(comp) + 8;
                int ty = y > 18 ? y - 13 : y + h + 2;
                int tx = Mth.clamp(x, 4, this.width - tw - 4);
                g.fill(tx, ty, tx + tw, ty + 12, 0xDD0F172A);
                g.drawString(this.font, comp, tx + 4, ty + 2, !e.visible ? 0xFFFCA5A5 : (sel ? 0xFF67E8F9 : 0xFFFDE047), false);
            }
        }

        // Top Floating Control Bar
        int barW = Math.min(this.width - 20, 460);
        int barH = 38;
        int bx = (this.width - barW) / 2;
        int by = 4;
        g.fill(bx - 1, by - 1, bx + barW + 1, by + barH + 1, 0xCC38D6FF);
        g.fill(bx, by, bx + barW, by + barH, 0xE60B1220);

        String title = "MODO EDIÇÃO UI (F8)  ·  Arrastar: Mover · Scroll: Escala · Dir.: Ocultar · Setas: 1px";
        SaoFont.drawFitted(g, this.font, SaoFont.text(title), bx + 8, by + 4, barW - 16, 0xFFE2E8F0, false);

        // 3 Action buttons inside top bar: [Guardar & Sair] [Reset Tudo] [Reset Selecionado]
        int btnY = by + 18;
        int btnH = 16;
        int saveW = 92;
        int resetSelW = 104;
        int resetAllW = 78;
        int saveX = bx + barW - saveW - 8;
        int resetAllX = saveX - resetAllW - 6;
        int resetSelX = resetAllX - resetSelW - 6;

        drawTopBtn(g, resetSelX, btnY, resetSelW, btnH, "Reset Elemento", 0xFF475569, 0xFF64748B, mouseX, mouseY);
        drawTopBtn(g, resetAllX, btnY, resetAllW, btnH, "Reset Tudo", 0xFFB91C1C, 0xFFDC2626, mouseX, mouseY);
        drawTopBtn(g, saveX, btnY, saveW, btnH, "Guardar & Sair", 0xFFE59B28, 0xFFF59E0B, mouseX, mouseY);

        if (selectedId != null) {
            SaoUiLayoutConfig.Entry se = SaoUiLayoutConfig.get(selectedId);
            String info = String.format("Sel: %s  X:%+.0f Y:%+.0f  %.2fx", selectedId, se.offsetX, se.offsetY, se.scale);
            SaoFont.drawFitted(g, this.font, SaoFont.text(info), bx + 8, btnY + 4, Math.max(60, resetSelX - bx - 14), 0xFF67E8F9, false);
        }
    }

    private void drawTopBtn(GuiGraphics g, int x, int y, int w, int h, String label, int col, int hovCol, int mx, int my) {
        boolean hov = mx >= x && mx <= x + w && my >= y && my <= y + h;
        g.fill(x, y, x + w, y + h, hov ? hovCol : col);
        SaoFont.drawCenteredFitted(g, this.font, SaoFont.text(label), x, y, w, h, 3, 0xFFFFFFFF, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Check top control bar buttons first
        int barW = Math.min(this.width - 20, 460);
        int bx = (this.width - barW) / 2;
        int by = 4;
        int btnY = by + 18;
        int btnH = 16;
        int saveW = 92;
        int resetSelW = 104;
        int resetAllW = 78;
        int saveX = bx + barW - saveW - 8;
        int resetAllX = saveX - resetAllW - 6;
        int resetSelX = resetAllX - resetSelW - 6;

        if (button == 0 && mouseY >= btnY && mouseY <= btnY + btnH) {
            if (mouseX >= saveX && mouseX <= saveX + saveW) {
                SaoUiLayoutConfig.save();
                playClick();
                this.onClose();
                return true;
            }
            if (mouseX >= resetAllX && mouseX <= resetAllX + resetAllW) {
                SaoUiLayoutConfig.resetAll();
                playClick();
                return true;
            }
            if (mouseX >= resetSelX && mouseX <= resetSelX + resetSelW && selectedId != null) {
                SaoUiLayoutConfig.Entry e = SaoUiLayoutConfig.get(selectedId);
                e.offsetX = 0;
                e.offsetY = 0;
                e.scale = 1.0F;
                e.visible = true;
                SaoUiLayoutConfig.save();
                playClick();
                return true;
            }
        }

        // Hit-test HUD boxes (reverse order so top-most wins)
        List<BoxDef> boxes = buildBoxes();
        for (int i = boxes.size() - 1; i >= 0; i--) {
            BoxDef b = boxes.get(i);
            int[] r = getTransformedRect(b);
            if (mouseX >= r[0] && mouseX <= r[0] + r[2] && mouseY >= r[1] && mouseY <= r[1] + r[3]) {
                selectedId = b.id;
                SaoUiLayoutConfig.Entry e = SaoUiLayoutConfig.get(b.id);
                if (button == 1) {
                    e.visible = !e.visible;
                    SaoUiLayoutConfig.save();
                    playClick();
                    return true;
                }
                if (button == 0) {
                    draggingId = b.id;
                    dragStartMouseX = mouseX;
                    dragStartMouseY = mouseY;
                    dragOrigOffX = e.offsetX;
                    dragOrigOffY = e.offsetY;
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingId != null && button == 0) {
            SaoUiLayoutConfig.Entry e = SaoUiLayoutConfig.get(draggingId);
            e.offsetX = Math.round(dragOrigOffX + (float) (mouseX - dragStartMouseX));
            e.offsetY = Math.round(dragOrigOffY + (float) (mouseY - dragStartMouseY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingId != null) {
            draggingId = null;
            SaoUiLayoutConfig.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        String target = selectedId;
        List<BoxDef> boxes = buildBoxes();
        for (int i = boxes.size() - 1; i >= 0; i--) {
            BoxDef b = boxes.get(i);
            int[] r = getTransformedRect(b);
            if (mouseX >= r[0] && mouseX <= r[0] + r[2] && mouseY >= r[1] && mouseY <= r[1] + r[3]) {
                target = b.id;
                selectedId = b.id;
                break;
            }
        }
        if (target != null) {
            SaoUiLayoutConfig.Entry e = SaoUiLayoutConfig.get(target);
            e.scale = Mth.clamp(e.scale + (scrollY > 0 ? 0.05F : -0.05F), 0.50F, 2.00F);
            SaoUiLayoutConfig.save();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (com.aincrad.ui.SaoUiFabricClient.UI_EDIT_KEY.matches(keyCode, scanCode)) {
            SaoUiLayoutConfig.save();
            this.onClose();
            return true;
        }
        if (selectedId != null) {
            float step = hasShiftDown() ? 10.0F : 1.0F;
            SaoUiLayoutConfig.Entry e = SaoUiLayoutConfig.get(selectedId);
            if (keyCode == GLFW.GLFW_KEY_LEFT)  { e.offsetX -= step; SaoUiLayoutConfig.save(); return true; }
            if (keyCode == GLFW.GLFW_KEY_RIGHT) { e.offsetX += step; SaoUiLayoutConfig.save(); return true; }
            if (keyCode == GLFW.GLFW_KEY_UP)    { e.offsetY -= step; SaoUiLayoutConfig.save(); return true; }
            if (keyCode == GLFW.GLFW_KEY_DOWN)  { e.offsetY += step; SaoUiLayoutConfig.save(); return true; }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        SaoUiLayoutConfig.save();
        super.onClose();
    }

    private void playClick() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(com.aincrad.ui.SaoUiSounds.SAO_CONFIRM, 1.0F, 0.80F));
        }
    }
}
