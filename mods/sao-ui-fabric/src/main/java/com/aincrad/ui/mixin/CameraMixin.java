package com.aincrad.ui.mixin;

import com.aincrad.ui.client.SaoCameraController;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Epic Fight-style decoupled 3rd-person TPS Camera + over-the-shoulder framing.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void move(float distanceOffset, float verticalOffset, float horizontalOffset);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract float getMaxZoom(float maxZoom);

    @Inject(method = "setup", at = @At("TAIL"))
    private void sao$applyEpicFightShoulderCamera(BlockGetter level, Entity entity, boolean detached,
                                                  boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (detached && !thirdPersonReverse && entity == mc.player && SaoCameraController.isTpsActive(mc)) {
            float yaw = SaoCameraController.getLerpedCamYaw(partialTick);
            float pitch = SaoCameraController.getLerpedCamPitch(partialTick);
            this.setRotation(yaw, pitch);
            this.setPosition(
                    Mth.lerp(partialTick, entity.xo, entity.getX()),
                    Mth.lerp(partialTick, entity.yo, entity.getY()) + entity.getEyeHeight(),
                    Mth.lerp(partialTick, entity.zo, entity.getZ())
            );
            this.move(-this.getMaxZoom(4.45F), 0.12F, -0.38F);
        } else if (detached && !thirdPersonReverse) {
            this.move(-0.45F, 0.12F, -0.38F);
        }
    }
}
