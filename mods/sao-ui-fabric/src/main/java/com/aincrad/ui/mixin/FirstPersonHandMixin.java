package com.aincrad.ui.mixin;

import com.aincrad.engine.anim.ArticulatedPlayerRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Epic Fight FirstPersonLayer equivalent:
 * Renders the 20-joint LBS arms + 3D .obj weapons in first-person during attacks, skills, guard, and parkour.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class FirstPersonHandMixin {
    @Inject(
            method = "renderHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/player/LocalPlayer;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void sao$renderFirstPersonArticulated(float partialTick, PoseStack poseStack,
                                                  MultiBufferSource.BufferSource buffer,
                                                  LocalPlayer player, int packedLight, CallbackInfo ci) {
        if (ArticulatedPlayerRenderer.tryRenderFirstPerson(player, partialTick, poseStack, buffer, packedLight)) {
            ci.cancel();
        }
    }
}
