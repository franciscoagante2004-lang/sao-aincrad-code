package com.aincrad.ui.mixin;

import com.aincrad.combat.client.SaoTextureHelper;
import com.aincrad.ui.SaoUiSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces the vanilla Minecraft "You Died!" screen with the 1:1 SAO anime
 * "You are dead" crimson hexagon banner and a matching crimson hexagon "Respawn" button
 * placed cleanly below it (no Title Screen button, no vanilla widgets) over a high-opacity
 * dark tint of the live world so you still see what happens around your body!
 */
@Mixin(DeathScreen.class)
public abstract class DeathScreenMixin extends Screen {

    @Unique
    private static final ResourceLocation TEX_YOU_ARE_DEAD =
            ResourceLocation.fromNamespaceAndPath("saoui", "textures/gui/sao_you_are_dead.png");
    @Unique
    private static final ResourceLocation TEX_RESPAWN_BTN =
            ResourceLocation.fromNamespaceAndPath("saoui", "textures/gui/sao_respawn_btn.png");
    @Unique
    private static final ResourceLocation TEX_RESPAWN_BTN_HOVER =
            ResourceLocation.fromNamespaceAndPath("saoui", "textures/gui/sao_respawn_btn_hover.png");

    @Unique
    private long aincrad$openedAtMs = 0L;

    protected DeathScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void aincrad$removeVanillaDeathButtons(CallbackInfo ci) {
        // Remove default Minecraft Respawn & Title Screen widgets completely
        this.clearWidgets();
        this.aincrad$openedAtMs = System.currentTimeMillis();
    }

    @Unique
    private int[] aincrad$computeRespawnBounds(int physW, int physH, float s, float popScale) {
        int bannerH = Math.round((820 * 460.0F / 1024.0F) * s * popScale);
        int cx = physW / 2;
        int cy = Math.round(physH * 0.41F);
        int by = cy - bannerH / 2;

        int btnW = Math.round(310 * s);
        int btnH = Math.round((310 * 128.0F / 512.0F) * s);
        int btnX = cx - btnW / 2;
        int btnY = by + bannerH + Math.round(34 * s);
        return new int[]{ btnX, btnY, btnW, btnH };
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void aincrad$renderSaoDeathScreen(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (aincrad$openedAtMs == 0L) {
            aincrad$openedAtMs = System.currentTimeMillis();
        }
        long elapsedMs = System.currentTimeMillis() - aincrad$openedAtMs;
        float t = Mth.clamp(elapsedMs / 360.0F, 0.0F, 1.0F);
        float ease = 1.0F - (float) Math.pow(1.0F - t, 3.0);

        Minecraft mc = Minecraft.getInstance();
        double guiScale = Math.max(1.0, mc.getWindow().getGuiScale());
        int physW = (int) Math.round(this.width * guiScale);
        int physH = (int) Math.round(this.height * guiScale);
        float s = Math.max(0.65F, Math.min(1.6F, physH / 1080.0F));
        int pmx = (int) Math.round(mouseX * guiScale);
        int pmy = (int) Math.round(mouseY * guiScale);

        // High-opacity dark overlay over live 3D world (~75-80%) so you still see what happens around your body!
        int aTop = Math.round(188 * ease);
        int aBot = Math.round(206 * ease);
        g.fillGradient(0, 0, this.width, this.height, (aTop << 24) | 0x050203, (aBot << 24) | 0x0A0204);

        g.pose().pushPose();
        g.pose().scale((float) (1.0 / guiScale), (float) (1.0 / guiScale), 1.0F);

        // 1. 1:1 SAO Anime "You are dead" Crimson Hexagon Banner
        float popScale = 0.92F + 0.08F * ease;
        int bannerW = Math.round(820 * s * popScale);
        int bannerH = Math.round((820 * 460.0F / 1024.0F) * s * popScale);
        int cx = physW / 2;
        int cy = Math.round(physH * 0.41F);
        int bx = cx - bannerW / 2;
        int by = cy - bannerH / 2;

        int tint = (Math.round(255 * ease) << 24) | 0xFFFFFF;
        SaoTextureHelper.blitSmoothTinted(g, TEX_YOU_ARE_DEAD, bx, by, bannerW, bannerH, tint);

        // 2. Custom SAO Crimson Hexagon "Respawn" button cleanly BELOW the banner (no Title Screen!)
        boolean ready = elapsedMs >= 500L;
        int[] rb = aincrad$computeRespawnBounds(physW, physH, s, popScale);
        boolean hover = ready && pmx >= rb[0] && pmx <= rb[0] + rb[2] && pmy >= rb[1] && pmy <= rb[1] + rb[3];
        float btnAlpha = ease * (ready ? 1.0F : 0.55F);
        int btnTint = (Math.round(255 * btnAlpha) << 24) | 0xFFFFFF;
        SaoTextureHelper.blitSmoothTinted(g, hover ? TEX_RESPAWN_BTN_HOVER : TEX_RESPAWN_BTN, rb[0], rb[1], rb[2], rb[3], btnTint);

        g.pose().popPose();
        ci.cancel();
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void aincrad$handleSaoRespawnClick(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button != 0) {
            cir.setReturnValue(false);
            return;
        }
        long elapsedMs = System.currentTimeMillis() - aincrad$openedAtMs;
        if (elapsedMs < 500L) {
            cir.setReturnValue(false);
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        double guiScale = Math.max(1.0, mc.getWindow().getGuiScale());
        int physW = (int) Math.round(this.width * guiScale);
        int physH = (int) Math.round(this.height * guiScale);
        float s = Math.max(0.65F, Math.min(1.6F, physH / 1080.0F));
        int pmx = (int) Math.round(mouseX * guiScale);
        int pmy = (int) Math.round(mouseY * guiScale);

        int[] rb = aincrad$computeRespawnBounds(physW, physH, s, 1.0F);
        if (pmx >= rb[0] && pmx <= rb[0] + rb[2] && pmy >= rb[1] && pmy <= rb[1] + rb[3]) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SaoUiSounds.SAO_CONFIRM, 1.0F, 0.85F));
            if (mc.player != null) {
                mc.player.respawn();
            }
            mc.setScreen(null);
            cir.setReturnValue(true);
            return;
        }
        cir.setReturnValue(false);
    }
}
