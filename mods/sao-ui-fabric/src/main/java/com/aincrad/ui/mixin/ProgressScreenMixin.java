package com.aincrad.ui.mixin;

import com.aincrad.combat.client.SaoAincradBackdrop;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla ProgressScreen (loading/converting/saving progress) with the Aincrad Floating Castle screen.
 */
@Mixin(ProgressScreen.class)
public abstract class ProgressScreenMixin {

    @Shadow @Nullable private Component header;
    @Shadow @Nullable private Component stage;
    @Shadow private int progress;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void aincrad$renderAincradProgress(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        String title = (this.header != null && !this.header.getString().isBlank())
                ? this.header.getString()
                : "Joining world...";
        String subtitle = (this.stage != null && !this.stage.getString().isBlank())
                ? this.stage.getString()
                : "Switching server - hold steady";
        float p = this.progress > 0 ? Mth.clamp(this.progress / 100.0F, 0.0F, 1.0F) : -1.0F;

        SaoAincradBackdrop.renderLoadingScreen(g, title, subtitle, p, false);
        ci.cancel();
    }
}
