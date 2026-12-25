package com.aincrad.ui.mixin;

import com.aincrad.engine.skill.SaoEntityState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents the camera FOV from zooming in when guarding slows MOVEMENT_SPEED.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class PlayerFovMixin {
    @Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
    private void sao$preventGuardFovZoom(boolean isFirstPerson, float fovEffectScale, CallbackInfoReturnable<Float> cir) {
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        if (self == mc.player && SaoEntityState.get(self).guarding) {
            cir.setReturnValue(1.0F);
        }
    }
}
