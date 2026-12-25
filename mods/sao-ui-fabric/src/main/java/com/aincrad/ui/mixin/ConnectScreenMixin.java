package com.aincrad.ui.mixin;

import com.aincrad.combat.client.SaoAincradBackdrop;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla ConnectScreen ("Connecting to the server...", "Encrypting...", "Joining world...")
 * with the Aincrad Floating Castle loading screen while preserving the Cancel button.
 */
@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin extends Screen {

    @Shadow private Component status;

    protected ConnectScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void aincrad$renderAincradConnect(GuiGraphics g, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        String titleStr = (this.status != null && !this.status.getString().isBlank())
                ? this.status.getString()
                : "Joining world...";
        SaoAincradBackdrop.renderLoadingScreen(
                g,
                titleStr,
                "Switching server - hold steady",
                -1.0F,
                false
        );
        // Keep the Cancel button visible & interactive
        for (GuiEventListener child : this.children()) {
            if (child instanceof Renderable renderable) {
                renderable.render(g, mouseX, mouseY, partialTick);
            }
        }
        ci.cancel();
    }
}
