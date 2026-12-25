package com.aincrad.ui.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
    @Unique
    private static boolean sao$isSuppressedCombatOrDeathParticle(ParticleOptions options) {
        if (options == null) return false;
        ParticleType<?> type = options.getType();
        return type == ParticleTypes.CRIT
                || type == ParticleTypes.ENCHANTED_HIT
                || type == ParticleTypes.DAMAGE_INDICATOR
                || type == ParticleTypes.SWEEP_ATTACK
                || type == ParticleTypes.POOF
                || type == ParticleTypes.CLOUD
                || type == ParticleTypes.EXPLOSION
                || type == ParticleTypes.EXPLOSION_EMITTER
                || type == ParticleTypes.HEART
                || type == ParticleTypes.ANGRY_VILLAGER
                || type == ParticleTypes.SMOKE
                || type == ParticleTypes.LARGE_SMOKE
                || type == ParticleTypes.ENTITY_EFFECT;
    }

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true, require = 0)
    private void sao$suppressCombatAndDeathParticles(
            ParticleOptions particleData,
            double x, double y, double z,
            double xSpeed, double ySpeed, double zSpeed,
            CallbackInfoReturnable<Particle> cir) {
        if (sao$isSuppressedCombatOrDeathParticle(particleData)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true, require = 0)
    private void sao$suppressDirectAddedCombatParticles(Particle particle, CallbackInfo ci) {
        if (particle == null) return;
        String cls = particle.getClass().getSimpleName();
        if (cls.equals("CritParticle")
                || cls.equals("AttackSweepParticle")
                || cls.equals("ExplodeParticle")
                || cls.equals("HeartParticle")) {
            ci.cancel();
        }
    }

    @Inject(
            method = "createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;)V",
            at = @At("HEAD"), cancellable = true, require = 0
    )
    private void sao$suppressCombatTrackingEmitter(Entity entity, ParticleOptions particleData, CallbackInfo ci) {
        if (sao$isSuppressedCombatOrDeathParticle(particleData)) ci.cancel();
    }

    @Inject(
            method = "createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;I)V",
            at = @At("HEAD"), cancellable = true, require = 0
    )
    private void sao$suppressCombatTrackingEmitterTimed(Entity entity, ParticleOptions particleData, int lifetime, CallbackInfo ci) {
        if (sao$isSuppressedCombatOrDeathParticle(particleData)) ci.cancel();
    }
}
