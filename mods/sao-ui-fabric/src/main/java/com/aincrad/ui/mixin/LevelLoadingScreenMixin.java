package com.aincrad.ui.mixin;

import com.aincrad.combat.client.SaoAincradBackdrop;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces the vanilla dirt + chunk-square world generation screen with the Aincrad Floating Castle loading screen.
 */
@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingScreenMixin {

    @Shadow @Final private StoringChunkProgressListener progressListener;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void aincrad$renderAincradLevelLoading(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        float progress = Mth.clamp(this.progressListener.getProgress() / 100.0F, 0.0F, 1.0F);
        SaoAincradBackdrop.renderLoadingScreen(
                g,
                "Generating world...",
                "Loading Floor 1 terrain - hold steady",
                progress,
                false
        );
        ci.cancel();
    }
}
