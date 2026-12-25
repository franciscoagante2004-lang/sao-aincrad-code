package com.aincrad.ui.mixin;

import com.aincrad.ui.client.SaoCameraController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps sprint active when moving in any direction (A/S/D) in free 3rd-person TPS mode.
 */
@Mixin(ClientInput.class)
public abstract class ClientInputSprintMixin {
    @Shadow
    public float leftImpulse;

    @Shadow
    public float forwardImpulse;

    @Inject(method = "hasForwardImpulse", at = @At("HEAD"), cancellable = true)
    private void sao$omniForwardImpulseInTps(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && (Object) this == mc.player.input && SaoCameraController.isFreeTpsMove(mc)) {
            cir.setReturnValue((this.forwardImpulse * this.forwardImpulse + this.leftImpulse * this.leftImpulse) > 1.0E-5F);
        }
    }
}
