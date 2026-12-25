package com.aincrad.ui.mixin;

import com.aincrad.ui.combat.SaoMobReactionManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1. Suppresses vanilla Minecraft nametags on mobs/bosses/dummies in LivingEntityRenderer (1.21.4).
 * 2. Applies Epic-Fight-style stagger / knockdown tilt to stunned mobs.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Unique
    private static final ThreadLocal<Boolean> SAO_IS_HUMANOID = new ThreadLocal<>();

    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
    private void sao$hideVanillaLivingName(LivingEntity entity, double squaredDistance, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof Mob) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("HEAD"))
    private void sao$captureEntityId(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        SaoMobReactionManager.setCurrentRenderEntityId(entity instanceof Mob ? entity.getId() : -1);
        SAO_IS_HUMANOID.set(state instanceof net.minecraft.client.renderer.entity.state.HumanoidRenderState);
    }

    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void sao$applyMobStaggerRotation(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float scale, CallbackInfo ci) {
        int id = SaoMobReactionManager.getCurrentRenderEntityId();
        if (id > 0) {
            var cr = SaoMobReactionManager.getClientReaction(id);
            if (cr != null) {
                boolean isHum = Boolean.TRUE.equals(SAO_IS_HUMANOID.get());
                if (cr.knockdown) {
                    float tilt = SaoMobReactionManager.getClientStaggerTiltDeg(id);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-tilt * 0.85F));
                } else if (!isHum) {
                    float tilt = SaoMobReactionManager.getClientStaggerTiltDeg(id);
                    if (tilt > 0.5F) {
                        poseStack.mulPose(Axis.XP.rotationDegrees(-tilt));
                    }
                }
            }
        }
    }
}
