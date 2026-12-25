package com.aincrad.engine.combat;

import com.aincrad.engine.anim.SaoEngineClip;

public final class AttackPhase {
    public enum StunType {
        NONE, SHORT, LONG, HOLD, KNOCKDOWN
    }

    public final String animPath;
    public final float startSec;
    public final float contactSec;
    public final float endSec;
    public final float recoverySec;
    public final float basisSpeed;
    public final float damageMultiplier;
    public final float impactMultiplier;
    public final float armorNegation;
    public final int maxStrikes;
    public final StunType stunType;
    public final MultiOBBCollider collider;
    public final String jointName;
    public final float staminaCost;
    public final int cooldownTicks;
    public final boolean dualHands;
    /** Pairs of [start01, end01] defining each distinct swing/hit window in normalized [0..1] phase time. */
    public final float[] hitWindows;

    public AttackPhase(
            String animPath,
            float startSec,
            float contactSec,
            float endSec,
            float recoverySec,
            float basisSpeed,
            float damageMultiplier,
            float impactMultiplier,
            float armorNegation,
            int maxStrikes,
            StunType stunType,
            MultiOBBCollider collider,
            String jointName,
            float staminaCost,
            int cooldownTicks,
            boolean dualHands,
            float... hitWindows
    ) {
        this.animPath = animPath;
        this.startSec = startSec;
        this.contactSec = contactSec;
        this.endSec = endSec;
        this.recoverySec = recoverySec;
        this.basisSpeed = basisSpeed;
        this.damageMultiplier = damageMultiplier;
        this.impactMultiplier = impactMultiplier;
        this.armorNegation = armorNegation;
        this.maxStrikes = maxStrikes;
        this.stunType = stunType;
        this.collider = collider;
        this.jointName = jointName;
        this.staminaCost = staminaCost;
        this.cooldownTicks = cooldownTicks;
        this.dualHands = dualHands;
        this.hitWindows = (hitWindows != null && hitWindows.length >= 2) ? hitWindows : new float[]{0.14F, 0.42F};
    }

    public float getEffectiveRecoverySec(SaoEngineClip clip) {
        if (clip != null && clip.maxTimeSec > 0.1F) {
            return Math.min(2.4F, clip.maxTimeSec);
        }
        return recoverySec;
    }

    public float getEffectiveContactSec(SaoEngineClip clip) {
        return getEffectiveRecoverySec(clip) * hitWindows[0];
    }

    public float getEffectiveEndSec(SaoEngineClip clip) {
        float lastEnd = hitWindows[hitWindows.length - 1];
        return getEffectiveRecoverySec(clip) * Math.max(0.45F, Math.min(0.88F, lastEnd + 0.14F));
    }

    public int getActiveHitWindow(float progress01) {
        for (int i = 0; i + 1 < hitWindows.length; i += 2) {
            if (progress01 >= hitWindows[i] && progress01 <= hitWindows[i + 1]) {
                return i / 2;
            }
        }
        return -1;
    }

    public int getHitWindowCount() {
        return Math.max(1, hitWindows.length / 2);
    }

    public static AttackPhase basic(String animPath, MultiOBBCollider collider, float speed, float dmgMult, StunType stun) {
        return new AttackPhase(animPath, 0.0F, 0.14F, 0.42F, 0.60F, speed, dmgMult, 1.0F, 0.0F, 3, stun, collider, "Tool_R", 0.0F, 0, false, 0.10F, 0.36F);
    }

    public static AttackPhase basic(String animPath, MultiOBBCollider collider, float speed, float dmgMult, StunType stun, boolean dualHands, float... windows) {
        return new AttackPhase(animPath, 0.0F, 0.14F, 0.42F, 0.60F, speed, dmgMult, 1.0F, 0.0F, 4, stun, collider, "Tool_R", 0.0F, 0, dualHands, windows);
    }

    public static AttackPhase skill(String animPath, MultiOBBCollider collider, float speed, float dmgMult, StunType stun) {
        return new AttackPhase(animPath, 0.0F, 0.18F, 0.68F, 1.00F, speed, dmgMult, 2.0F, 15.0F, 6, stun, collider, "Tool_R", 4.0F, 140, false, 0.14F, 0.55F);
    }

    public static AttackPhase skill(String animPath, MultiOBBCollider collider, float speed, float dmgMult, StunType stun, boolean dualHands, float... windows) {
        return new AttackPhase(animPath, 0.0F, 0.18F, 0.68F, 1.00F, speed, dmgMult, 2.0F, 15.0F, 6, stun, collider, "Tool_R", 4.0F, 140, dualHands, windows);
    }
}
