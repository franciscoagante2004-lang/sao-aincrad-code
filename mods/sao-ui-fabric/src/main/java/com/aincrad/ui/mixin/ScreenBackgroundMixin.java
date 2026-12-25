package com.aincrad.ui.mixin;

import com.aincrad.combat.client.SaoAincradBackdrop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces ALL remaining vanilla Minecraft menu backgrounds (panorama & dirt/stone background
 * in Select World, Create World, Multiplayer, Options, Resource Packs, Disconnected, etc.)
 * AND GenericMessageScreen ("Saving world...", "Preparing for world creation...")
 * with the atmospheric Aincrad Floating Castle backdrop so zero vanilla backgrounds ever appear!
 */
@Mixin(Screen.class)
public abstract class ScreenBackgroundMixin {

    @Shadow @Nullable protected Minecraft minecraft;
    @Shadow @Final protected Component title;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void aincrad$interceptGenericMessageScreen(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if ((Object) this instanceof GenericMessageScreen) {
            String titleStr = (this.title != null && !this.title.getString().isBlank())
                    ? this.title.getString()
                    : "Loading Aincrad...";
            SaoAincradBackdrop.renderLoadingScreen(
                    g,
                    titleStr,
                    "Synchronizing NerveGear - hold steady",
                    -1.0F,
                    false
            );
            ci.cancel();
        }
    }

    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void aincrad$replaceVanillaPanorama(GuiGraphics g, float partialTick, CallbackInfo ci) {
        SaoAincradBackdrop.renderBackdrop(g, 0.28F);
        ci.cancel();
    }

    @Inject(method = "renderMenuBackground(Lnet/minecraft/client/gui/GuiGraphics;IIII)V", at = @At("HEAD"), cancellable = true)
    private void aincrad$replaceVanillaMenuBg(GuiGraphics g, int x, int y, int width, int height, CallbackInfo ci) {
        if (this.minecraft == null || this.minecraft.level == null) {
            SaoAincradBackdrop.renderBackdrop(g, 0.42F);
            ci.cancel();
        }
    }
}
