package com.aincrad.ui.mixin;

import com.aincrad.ui.client.SaoCameraController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows sprinting in any horizontal direction in free 3rd-person TPS mode
 * because the character rotates smoothly to face the movement direction.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerSprintMixin {
    @Shadow
    public ClientInput input;

    @Inject(method = "hasEnoughImpulseToStartSprinting", at = @At("HEAD"), cancellable = true)
    private void sao$allowOmniSprintInTps(CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (self == mc.player && SaoCameraController.isFreeTpsMove(mc)) {
            Vec2 move = this.input.getMoveVector();
            float magSq = move.x * move.x + move.y * move.y;
            cir.setReturnValue(self.isUnderWater() ? magSq > 1.0E-5F : magSq >= 0.64F);
        }
    }
}
