package com.aincrad.ui.mixin;

import com.aincrad.combat.client.SaoAincradBackdrop;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla Mojang red splash screen with the atmospheric Aincrad Floating Castle
 * loading screen + rotating cyan SAO ring + sleek bottom progress line.
 * Uses safeNoFont=true during early bootstrap so it NEVER touches Font/rendertype_text
 * before Minecraft 1.21.4 finishes loading core shaders & font glyphs.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {

    @Shadow @Final private Minecraft minecraft;
    @Shadow private float currentProgress;
    @Shadow private long fadeOutStart;

    @Inject(method = "render", at = @At("TAIL"))
    private void aincrad$renderSaoLoadingHud(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (this.fadeOutStart != -1L) return;
        // Always render SAO Aincrad loading overlay from sao-ui-mod

        float progress = Mth.clamp(this.currentProgress, 0.0F, 1.0F);
        SaoAincradBackdrop.renderLoadingScreen(
                g,
                "LINK START...",
                "Initializing NerveGear & Aincrad...",
                progress,
                true
        );
    }
}
