package com.aincrad.ui.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses vanilla Minecraft nametags on mobs/bosses/dummies so only our SAO 3D nameplate renders.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity> {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Entity;D)Z", at = @At("HEAD"), cancellable = true)
    private void sao$hideVanillaMobName(T entity, double squaredDistance, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof Mob) {
            cir.setReturnValue(false);
        }
    }
}
