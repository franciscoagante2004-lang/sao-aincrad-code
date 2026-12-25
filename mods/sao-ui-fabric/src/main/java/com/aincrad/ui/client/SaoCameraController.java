package com.aincrad.ui.client;

import com.aincrad.engine.skill.SaoEntityState;
import com.aincrad.ui.client.anim.SaoMovementController;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Epic Fight-style TPS Camera:
 * - Restricts camera modes strictly to 2 modes: FIRST_PERSON and THIRD_PERSON_BACK (skips THIRD_PERSON_FRONT).
 * - Decouples 3rd-person camera orbit from player body rotation so moving the mouse orbits freely 360°.
 * - Smoothly turns the character toward movement direction (WASD relative to camera) or camera aim when attacking/guarding.
 */
public final class SaoCameraController {
    private static LivingEntity lockedTarget = null;
    private static float camYaw = 0.0F;
    private static float camPitch = 15.0F;
    private static float prevCamYaw = 0.0F;
    private static float prevCamPitch = 15.0F;
    private static boolean wasTps = false;

    private SaoCameraController() {}

    public static LivingEntity getLockedTarget() {
        return lockedTarget;
    }

    public static boolean isTpsActive(Minecraft mc) {
        return mc != null && mc.player != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK;
    }

    public static boolean isFreeTpsMove(Minecraft mc) {
        if (!isTpsActive(mc)) return false;
        Player player = mc.player;
        if (player == null) return false;
        SaoEntityState state = SaoEntityState.get(player);
        return state.activePhase == null && !state.guarding && !state.chargingSkill && lockedTarget == null;
    }

    public static float getCamYaw() {
        return camYaw;
    }

    public static float getLerpedCamYaw(float partialTick) {
        return Mth.rotLerp(partialTick, prevCamYaw, camYaw);
    }

    public static float getLerpedCamPitch(float partialTick) {
        return Mth.lerp(partialTick, prevCamPitch, camPitch);
    }

    public static void turnCamera(double yawDelta, double pitchDelta) {
        camYaw = Mth.wrapDegrees(camYaw + (float) yawDelta * 0.15F);
        camPitch = Mth.clamp(camPitch + (float) pitchDelta * 0.15F, -80.0F, 80.0F);
    }

    public static void toggleLockOn(Minecraft mc) {
        Player player = mc.player;
        if (player == null || mc.level == null) return;
        if (lockedTarget != null) {
            lockedTarget = null;
            return;
        }

        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = isTpsActive(mc)
                ? Vec3.directionFromRotation(camPitch, camYaw)
                : player.getLookAngle();
        AABB box = player.getBoundingBox().inflate(24.0);
        List<LivingEntity> candidates = mc.level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && e.isAlive() && !e.isSpectator() && player.hasLineOfSight(e));

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity cand : candidates) {
            Vec3 to = cand.getEyePosition(1.0F).subtract(eye);
            double dist = to.length();
            if (dist < 0.5 || dist > 24.0) continue;
            double dot = to.normalize().dot(look);
            if (dot < 0.35) continue;
            double score = dist * (1.5 - dot);
            if (score < bestScore) {
                bestScore = score;
                best = cand;
            }
        }
        lockedTarget = best;
    }

    public static void tick(Minecraft mc) {
        // Only allow 2 camera modes: First Person & Third Person Back
        if (mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }

        Player player = mc.player;
        if (player == null || mc.level == null) {
            wasTps = false;
            return;
        }

        boolean isTps = (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK);
        if (isTps && !wasTps) {
            camYaw = prevCamYaw = player.getYRot();
            camPitch = prevCamPitch = Mth.clamp(player.getXRot(), -80.0F, 80.0F);
        } else if (!isTps && wasTps) {
            player.setYRot(camYaw);
            player.setXRot(camPitch);
            player.yRotO = camYaw;
            player.xRotO = camPitch;
        }
        wasTps = isTps;

        prevCamYaw = camYaw;
        prevCamPitch = camPitch;

        if (mc.screen != null) return;

        // Lock-on tracking
        if (lockedTarget != null) {
            if (!lockedTarget.isAlive() || lockedTarget.isRemoved() || player.distanceToSqr(lockedTarget) > 28.0 * 28.0) {
                lockedTarget = null;
            } else {
                Vec3 eye = player.getEyePosition(1.0F);
                Vec3 targetPos = lockedTarget.position().add(0.0, lockedTarget.getBbHeight() * 0.65, 0.0);
                Vec3 diff = targetPos.subtract(eye);
                double horiz = Math.hypot(diff.x, diff.z);
                float targetYaw = (float) (Math.atan2(diff.z, diff.x) * (180.0 / Math.PI)) - 90.0F;
                float targetPitch = (float) -(Math.atan2(diff.y, horiz) * (180.0 / Math.PI));

                if (isTps) {
                    camYaw = Mth.wrapDegrees(camYaw + Mth.wrapDegrees(targetYaw - camYaw) * 0.25F);
                    camPitch = Mth.clamp(camPitch + (targetPitch - camPitch) * 0.25F, -80.0F, 80.0F);
                } else {
                    player.setYRot(player.getYRot() + Mth.wrapDegrees(targetYaw - player.getYRot()) * 0.25F);
                    player.setXRot(Mth.clamp(player.getXRot() + (targetPitch - player.getXRot()) * 0.25F, -80.0F, 80.0F));
                }
            }
        }

        if (!isTps) return;

        SaoEntityState state = SaoEntityState.get(player);
        boolean combatAim = state.activePhase != null || state.guarding || state.chargingSkill || lockedTarget != null || SaoMovementController.isDashActive();

        float targetBodyYaw = player.getYRot();
        boolean shouldTurnBody = false;

        if (combatAim) {
            targetBodyYaw = camYaw;
            shouldTurnBody = true;
        } else if (Math.abs(player.zza) > 0.05F || Math.abs(player.xxa) > 0.05F) {
            // Compute world movement direction relative to camera yaw
            float moveOffsetDeg = (float) Math.toDegrees(Math.atan2(-player.xxa, player.zza));
            targetBodyYaw = Mth.wrapDegrees(camYaw + moveOffsetDeg);
            shouldTurnBody = true;
        }

        if (shouldTurnBody) {
            float diff = Mth.wrapDegrees(targetBodyYaw - player.getYRot());
            float newYaw = Mth.wrapDegrees(player.getYRot() + diff * 0.35F);
            player.setYRot(newYaw);
            player.yBodyRot = newYaw;
            player.yHeadRot = newYaw + Mth.clamp(Mth.wrapDegrees(camYaw - newYaw), -50.0F, 50.0F);
        } else {
            // Standing still: camera orbits freely 360°, head looks subtly toward camera if within natural neck range
            float neckDiff = Mth.wrapDegrees(camYaw - player.yBodyRot);
            if (Math.abs(neckDiff) <= 65.0F) {
                player.yHeadRot = player.yBodyRot + neckDiff * 0.65F;
            } else {
                player.yHeadRot = Mth.rotLerp(0.18F, player.yHeadRot, player.yBodyRot);
            }
        }
        player.setXRot(Mth.clamp(camPitch * 0.5F, -45.0F, 45.0F));
    }
}
