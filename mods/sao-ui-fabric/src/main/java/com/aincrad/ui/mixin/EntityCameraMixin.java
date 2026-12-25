package com.aincrad.ui.mixin;

import com.aincrad.ui.client.SaoCameraController;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Decouples mouse rotation from player body in 3rd-person TPS mode and moves relative to camera yaw.
 */
@Mixin(Entity.class)
public abstract class EntityCameraMixin {
    @Shadow
    public abstract Vec3 getDeltaMovement();

    @Shadow
    public abstract void setDeltaMovement(Vec3 motion);

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void sao$turnTpsCamera(double yRot, double xRot, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if ((Object) this == mc.player && SaoCameraController.isTpsActive(mc)) {
            SaoCameraController.turnCamera(yRot, xRot);
            ci.cancel();
        }
    }

    @Inject(method = "moveRelative", at = @At("HEAD"), cancellable = true)
    private void sao$moveRelativeToTpsCamera(float speed, Vec3 input, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if ((Object) this == mc.player && SaoCameraController.isTpsActive(mc)) {
            double lenSq = input.lengthSqr();
            if (lenSq >= 1.0E-7) {
                Vec3 scaled = (lenSq > 1.0 ? input.normalize() : input).scale(speed);
                float yawRad = SaoCameraController.getCamYaw() * Mth.DEG_TO_RAD;
                float sin = Mth.sin(yawRad);
                float cos = Mth.cos(yawRad);
                this.setDeltaMovement(this.getDeltaMovement().add(
                        scaled.x * cos - scaled.z * sin,
                        scaled.y,
                        scaled.z * cos + scaled.x * sin
                ));
            }
            ci.cancel();
        }
    }
}
