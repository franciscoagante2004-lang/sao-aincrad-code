package com.aincrad.ui.mixin;

import com.aincrad.combat.client.SaoAincradBackdrop;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla "Loading terrain..." screen with the Aincrad Floating Castle "Joining world..." screen.
 */
@Mixin(ReceivingLevelScreen.class)
public abstract class ReceivingLevelScreenMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void aincrad$renderAincradReceivingLevel(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        SaoAincradBackdrop.renderLoadingScreen(
                g,
                "Joining world...",
                "Synchronizing NerveGear - hold steady",
                -1.0F,
                false
        );
        ci.cancel();
    }
}
