package com.aincrad.engine.skill;

import com.aincrad.engine.anim.SaoEngineClip;
import com.aincrad.engine.combat.AttackPhase;
import com.aincrad.engine.combat.WeaponCapability;
import com.aincrad.ui.SaoUiSounds;
import com.aincrad.ui.combat.SaoMobReactionManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Full Epic-Fight-style Entity State Machine per entity:
 * - States: IDLE/LOCOMOTION, GUARD, PARRY, ATTACK (ANTICIPATION -> CONTACT -> RECOVERY), DODGE, STUN, KNOCKDOWN
 * - Input Buffer (Action Reservation) + 16-tick combo timeout for seamless Swing 1 -> Swing 2 -> Swing 3 chaining
 * - Stamina pool + regeneration + Guard Break + Dodge/Parry Rewards
 * - Root Motion forward propulsion synced to each animation's Root bone
 * - Dynamic clip-duration phase windows + MultiOBBCollider hit detection + armorNegation
 */
public final class SaoEntityState {
    private static final Map<UUID, SaoEntityState> STATES = new ConcurrentHashMap<>();

    public AttackPhase activePhase = null;
    public SaoEngineClip activeClip = null;
    public float elapsedSec = 0.0F;
    public float prevProgress01 = 0.0F;
    public int comboIndex = 0;
    public int ticksSinceLastAction = 0;

    // Input Buffer (Epic Fight ControlEngine attack reservation)
    public boolean bufferedAttack = false;
    public int bufferedAttackTicks = 0;
    private WeaponCapability bufferedCap = null;
    private boolean bufferedSprinting = false;
    private boolean bufferedAirborne = false;

    // Innate Skills & Stamina
    public float innateCharge = 1.0F;
    public int skill1CooldownTicks = 0;
    public int skill2CooldownTicks = 0;
    public float maxStamina = 15.0F;
    public float stamina = 15.0F;
    public float staminaRegenBonus = 0.0F;
    public int staminaRegenDelayTicks = 0;

    // Guard / Parry / Dodge / Stun / Counter Buff
    public boolean holdingGuard = false;
    public boolean guarding = false;
    public int parryTicks = 0;
    public int iframeTicks = 0;
    public int stunTicks = 0;
    public int counterBuffTicks = 0;
    public int combatTicks = 0;
    public int clientCombatTicks = 0;
    public int lastObservedHurtTime = 0;
    public boolean knockdown = false;

    // Non-attack reaction clip (hit_short, hit_long, knockdown, guard_hit, guard_break, parry_active)
    public SaoEngineClip reactionClip = null;
    public float reactionElapsedSec = 0.0F;
    public float reactionPrevProgress01 = 0.0F;
    public float reactionDurationSec = 0.0F;

    public final Set<Integer> hitEntitiesThisPhase = new HashSet<>();

    public static SaoEntityState get(LivingEntity entity) {
        return STATES.computeIfAbsent(entity.getUUID(), id -> new SaoEntityState());
    }

    public static void clear(UUID uuid) {
        STATES.remove(uuid);
    }

    public boolean chargingSkill = false;
    public int chargeTicks = 0;
    public final int maxChargeTicks = 30;
    public SaoEngineClip chargingClip = null;
    public float chargeDamageBonus = 1.0F;

    public boolean isInaction() {
        return activePhase != null || chargingSkill || stunTicks > 0 || iframeTicks > 0 || knockdown;
    }

    /**
     * Allows cancelling attack recovery into Dodge or Guard/Parry immediately after a hit connects
     * (or once the swing's active hit window has passed), instead of waiting for full recovery.
     */
    public boolean canDefenseCancel() {
        if (stunTicks > 0 || knockdown || iframeTicks > 0 || chargingSkill) return false;
        if (activePhase == null) return true;
        if (!hitEntitiesThisPhase.isEmpty()) return true;
        float rec = activePhase.getEffectiveRecoverySec(activeClip);
        float lastEnd = activePhase.hitWindows[activePhase.hitWindows.length - 1];
        return elapsedSec >= rec * Math.min(0.40F, lastEnd);
    }

    public void cancelAttackForDefense() {
        this.activePhase = null;
        this.activeClip = null;
        this.chargeDamageBonus = 1.0F;
        this.hitEntitiesThisPhase.clear();
        clearBuffer();
    }

    public boolean hasSuperArmor() {
        return activePhase != null && (activePhase.staminaCost > 0.0F || activePhase.stunType == AttackPhase.StunType.KNOCKDOWN);
    }

    public boolean canBasicAttack() {
        if (stunTicks > 0 || knockdown) return false;
        if (activePhase == null) return true;
        float rec = activePhase.getEffectiveRecoverySec(activeClip);
        return elapsedSec >= activePhase.getEffectiveEndSec(activeClip) && elapsedSec < rec;
    }

    public void bufferBasicAttack(WeaponCapability cap, boolean sprinting, boolean airborne) {
        if (stunTicks > 0 || knockdown || cap == null) return;
        this.bufferedAttack = true;
        this.bufferedAttackTicks = 12;
        this.bufferedCap = cap;
        this.bufferedSprinting = sprinting;
        this.bufferedAirborne = airborne;
    }

    public void clearBuffer() {
        this.bufferedAttack = false;
        this.bufferedAttackTicks = 0;
        this.bufferedCap = null;
    }

    public float getProgress01() {
        if (activePhase == null) return 0.0F;
        float rec = activePhase.getEffectiveRecoverySec(activeClip);
        return Math.min(1.0F, elapsedSec / Math.max(0.05F, rec));
    }

    public float getInterpolatedProgress01(float partialTick) {
        if (activePhase == null) return 0.0F;
        float curr = getProgress01();
        return prevProgress01 + (curr - prevProgress01) * Mth.clamp(partialTick, 0.0F, 1.0F);
    }

    public float getReactionProgress01(float partialTick) {
        if (reactionClip == null || reactionDurationSec <= 0.01F) return 0.0F;
        float curr = Math.min(1.0F, reactionElapsedSec / reactionDurationSec);
        return reactionPrevProgress01 + (curr - reactionPrevProgress01) * Mth.clamp(partialTick, 0.0F, 1.0F);
    }

    public String getActiveAnimKey() {
        if (activePhase == null) return null;
        return activePhase.animPath + "#" + comboIndex;
    }

    public boolean consumeStamina(float amount, boolean allowPartial) {
        if (amount <= 0.0F) return true;
        if (!allowPartial && stamina < amount) return false;
        stamina = Math.max(0.0F, stamina - amount);
        staminaRegenDelayTicks = 16;
        return true;
    }

    public void restoreStamina(float amount) {
        stamina = Math.min(maxStamina, stamina + Math.max(0.0F, amount));
    }

    public void triggerReaction(String animPath, float durationSec) {
        SaoEngineClip clip = SaoEngineClip.get(animPath);
        if (clip == null) return;
        this.reactionClip = clip;
        this.reactionElapsedSec = 0.0F;
        this.reactionPrevProgress01 = 0.0F;
        this.reactionDurationSec = Math.max(0.12F, durationSec > 0.0F ? durationSec : clip.maxTimeSec);
    }

    public void startCharge(String chargeAnimPath) {
        this.chargingSkill = true;
        this.chargeTicks = 0;
        this.chargingClip = SaoEngineClip.get(chargeAnimPath);
        this.guarding = false;
        this.reactionClip = null;
        clearBuffer();
    }

    public void releaseCharge(AttackPhase phase) {
        float charge01 = Math.min(1.0F, this.chargeTicks / (float) this.maxChargeTicks);
        this.chargingSkill = false;
        this.chargingClip = null;
        this.chargeDamageBonus = 1.0F + 0.55F * charge01;
        this.chargeTicks = 0;
        if (phase != null) {
            startPhase(phase);
        } else {
            this.chargeDamageBonus = 1.0F;
        }
    }

    public void startPhase(AttackPhase phase) {
        this.activePhase = phase;
        this.activeClip = SaoEngineClip.get(phase.animPath);
        this.elapsedSec = 0.0F;
        this.prevProgress01 = 0.0F;
        this.ticksSinceLastAction = 0;
        this.combatTicks = 100;
        this.clientCombatTicks = 100;
        this.hitEntitiesThisPhase.clear();
        this.guarding = false;
        this.reactionClip = null;
        clearBuffer();
        this.lastHitWindowIdx = -1;
    }

    private int lastHitWindowIdx = -1;

    public void startGuard() {
        this.holdingGuard = true;
        if (!guarding && stamina > 0.5F && canDefenseCancel()) {
            if (activePhase != null) cancelAttackForDefense();
            guarding = true;
            parryTicks = 7; // 0.35s Perfect Parry window
        }
    }

    public void stopGuard() {
        this.holdingGuard = false;
        guarding = false;
        parryTicks = 0;
    }

    private static float getAttackSpeedScale(Player player) {
        var attr = player.getAttribute(Attributes.ATTACK_SPEED);
        float raw = attr != null ? (float) attr.getValue() : 4.0F;
        return Mth.clamp(raw / 4.0F, 0.70F, 1.80F);
    }

    private void tickCommonTimers(Player player) {
        if (stunTicks > 0) {
            stunTicks--;
            if (stunTicks == 0) knockdown = false;
        }
        if (chargingSkill) {
            chargeTicks = Math.min(maxChargeTicks, chargeTicks + 1);
            player.setSprinting(false);
        }
        if (parryTicks > 0) parryTicks--;
        if (iframeTicks > 0) iframeTicks--;
        if (skill1CooldownTicks > 0) skill1CooldownTicks--;
        if (skill2CooldownTicks > 0) skill2CooldownTicks--;
        if (counterBuffTicks > 0) counterBuffTicks--;
        if (player.level().isClientSide) {
            if (clientCombatTicks > 0) clientCombatTicks--;
            if (activePhase != null || guarding || player.hurtTime > lastObservedHurtTime) {
                clientCombatTicks = 100;
            }
            lastObservedHurtTime = player.hurtTime;
        } else {
            if (combatTicks > 0) combatTicks--;
            if (activePhase != null || guarding || player.hurtTime > 0) {
                combatTicks = 100;
            }
        }

        if (staminaRegenDelayTicks > 0) {
            staminaRegenDelayTicks--;
        } else if (!guarding && activePhase == null && stamina < maxStamina) {
            stamina = Math.min(maxStamina, stamina + 0.18F + staminaRegenBonus);
        }

        if (bufferedAttackTicks > 0) {
            bufferedAttackTicks--;
            if (bufferedAttackTicks == 0) clearBuffer();
        }

        if (reactionClip != null) {
            reactionPrevProgress01 = Math.min(1.0F, reactionElapsedSec / Math.max(0.05F, reactionDurationSec));
            reactionElapsedSec += 0.05F;
            if (reactionElapsedSec >= reactionDurationSec) {
                reactionClip = null;
            }
        }

        if (activePhase == null) {
            ticksSinceLastAction++;
            if (ticksSinceLastAction > 16) {
                comboIndex = 0;
            }
        } else {
            ticksSinceLastAction = 0;
        }
    }

    public void tickClient(Player player) {
        tickCommonTimers(player);
        if (activePhase == null) return;

        float rec = activePhase.getEffectiveRecoverySec(activeClip);
        float end = activePhase.getEffectiveEndSec(activeClip);
        elapsedSec += 0.05F * activePhase.basisSpeed * getAttackSpeedScale(player);
        float currProgress01 = Math.min(1.0F, elapsedSec / Math.max(0.05F, rec));

        applyRootMotion(player, prevProgress01, currProgress01);
        prevProgress01 = currProgress01;

        // Epic Fight seamless combo chaining: fire buffered attack immediately when swing reaches endSec!
        if (bufferedAttack && bufferedCap != null && elapsedSec >= end && stunTicks <= 0) {
            triggerBufferedAttack(player);
            return;
        }

        if (elapsedSec >= rec) {
            activePhase = null;
            activeClip = null;
            chargeDamageBonus = 1.0F;
        }
    }

    public void tickServer(Player player) {
        tickCommonTimers(player);
        if (activePhase == null) return;

        float rec = activePhase.getEffectiveRecoverySec(activeClip);
        float contact = activePhase.getEffectiveContactSec(activeClip);
        float end = activePhase.getEffectiveEndSec(activeClip);

        elapsedSec += 0.05F * activePhase.basisSpeed * getAttackSpeedScale(player);
        float currProgress01 = Math.min(1.0F, elapsedSec / Math.max(0.05F, rec));

        applyRootMotion(player, prevProgress01, currProgress01);

        int winIdx = activePhase.getActiveHitWindow(currProgress01);
        if (winIdx >= 0 && winIdx != lastHitWindowIdx) {
            lastHitWindowIdx = winIdx;
            hitEntitiesThisPhase.clear();
            String ap = activePhase.animPath != null ? activePhase.animPath : "";
            SoundEvent swingSound = pickSwingSound(player.getMainHandItem(), ap, activePhase.cooldownTicks > 0);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    swingSound, SoundSource.PLAYERS, 0.85F, 0.94F + (float) Math.random() * 0.14F);
        }

        if (winIdx >= 0 && activePhase.collider != null) {
            var hits = activePhase.collider.selectHitResults(player, activeClip, activePhase.jointName, activePhase.dualHands, prevProgress01, currProgress01);
            int winCount = activePhase.getHitWindowCount();
            float perHitDmgScale = winCount > 1 ? (1.0F / winCount) * 1.15F : 1.0F;
            for (var hit : hits) {
                LivingEntity target = hit.entity();
                if (hitEntitiesThisPhase.size() >= activePhase.maxStrikes) break;
                if (hitEntitiesThisPhase.add(target.getId())) {
                    float baseDmg = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    float counterMult = (counterBuffTicks > 0) ? 1.25F : 1.0F;
                    float armorPierce = 1.0F + (activePhase.armorNegation * 0.008F);
                    float finalDmg = Math.max(1.0F, baseDmg * activePhase.damageMultiplier * perHitDmgScale * counterMult * armorPierce * chargeDamageBonus);
                    Vec3 preVel = target.getDeltaMovement();
                    target.hurt(player.damageSources().playerAttack(player), finalDmg);
                    if (counterBuffTicks > 0) counterBuffTicks = 0;

                    String ap = activePhase.animPath != null ? activePhase.animPath : "";
                    SoundEvent hitSound = pickHitSound(player.getMainHandItem(), ap, activePhase.stunType);
                    player.level().playSound(null, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                            hitSound, SoundSource.PLAYERS, 0.90F, 0.95F + (float) Math.random() * 0.12F);

                    SaoEntityState targetState = SaoEntityState.get(target);
                    double dx = target.getX() - player.getX();
                    double dz = target.getZ() - player.getZ();
                    double dist = Math.max(0.001, Math.hypot(dx, dz));
                    double kb = switch (activePhase.stunType) {
                        case KNOCKDOWN -> 0.42;
                        case LONG -> 0.28;
                        case SHORT -> 0.16;
                        default -> 0.10;
                    };
                    if (targetState.hasSuperArmor() && activePhase.stunType != AttackPhase.StunType.KNOCKDOWN) {
                        kb *= 0.25;
                    }
                    // RPG horizontal knockback: never bounce grounded mobs up into the air!
                    double nextY = Math.min(preVel.y, 0.0);
                    target.setDeltaMovement((dx / dist) * kb, nextY, (dz / dist) * kb);
                    target.hurtMarked = true;

                    int appliedStun = 0;
                    boolean appliedKd = false;
                    if (!targetState.hasSuperArmor() || activePhase.stunType == AttackPhase.StunType.KNOCKDOWN) {
                        if (activePhase.stunType == AttackPhase.StunType.KNOCKDOWN) {
                            targetState.stunTicks = 24;
                            targetState.knockdown = true;
                            targetState.triggerReaction("ef/combat/knockdown", 1.1F);
                            appliedStun = 24;
                            appliedKd = true;
                        } else if (activePhase.stunType == AttackPhase.StunType.LONG) {
                            targetState.stunTicks = 14;
                            targetState.triggerReaction("ef/combat/hit_long", 0.55F);
                            appliedStun = 14;
                        } else if (activePhase.stunType == AttackPhase.StunType.SHORT) {
                            targetState.stunTicks = 8;
                            targetState.triggerReaction("ef/combat/hit_short", 0.32F);
                            appliedStun = 8;
                        }
                    }
                    int hitColor = activePhase.cooldownTicks > 0 ? 0x4CE8FF : 0xFF3A44;
                    SaoMobReactionManager.onMobHit(target, appliedStun, appliedKd,
                            hit.hitX(), hit.hitY(), hit.hitZ(),
                            hit.dirX(), hit.dirY(), hit.dirZ(),
                            Math.max(0.75F, target.getBbWidth()), hitColor);
                    innateCharge = Math.min(1.0F, innateCharge + 0.18F);
                }
            }
        }

        prevProgress01 = currProgress01;

        if (bufferedAttack && bufferedCap != null && elapsedSec >= end && stunTicks <= 0) {
            triggerBufferedAttack(player);
            return;
        }

        if (elapsedSec >= rec) {
            activePhase = null;
            activeClip = null;
            chargeDamageBonus = 1.0F;
            hitEntitiesThisPhase.clear();
        }
    }

    private void triggerBufferedAttack(Player player) {
        WeaponCapability cap = bufferedCap;
        boolean sprinting = bufferedSprinting;
        boolean airborne = bufferedAirborne;
        clearBuffer();
        if (airborne && cap.airSlash != null) {
            startPhase(cap.airSlash);
        } else if (sprinting && cap.dashAttack != null) {
            startPhase(cap.dashAttack);
        } else if (!cap.combo.isEmpty()) {
            startPhase(cap.combo.get(comboIndex % cap.combo.size()));
            comboIndex = (comboIndex + 1) % cap.combo.size();
        }
    }

    private void applyRootMotion(Player player, float prevP, float currP) {
        if (activeClip == null) return;
        Vector3f delta = activeClip.sampleRootDelta(prevP, currP);
        if (Math.abs(delta.y) < 0.005F && Math.abs(delta.x) < 0.005F) return;

        float yawRad = (float) Math.toRadians(player.getYRot());
        float fwdX = (float) -Math.sin(yawRad);
        float fwdZ = (float) Math.cos(yawRad);
        float rightX = (float) Math.cos(yawRad);
        float rightZ = (float) Math.sin(yawRad);

        double vx = (fwdX * delta.y + rightX * delta.x) * 0.78;
        double vz = (fwdZ * delta.y + rightZ * delta.x) * 0.78;
        Vec3 cur = player.getDeltaMovement();
        player.setDeltaMovement(cur.x * 0.35 + vx, cur.y + Math.max(0.0, delta.z * 0.25), cur.z * 0.35 + vz);
        player.hurtMarked = true;
    }

    private static SoundEvent pickSwingSound(net.minecraft.world.item.ItemStack stack, String ap, boolean isSkill) {
        if (isSkill && (ap.contains("nf_sword") || ap.contains("dual"))) return SaoUiSounds.EF_ARCSLASH;
        if (ap.contains("nf_sword") || ap.contains("dual")) return SaoUiSounds.EF_WHOOSH_LIGHT;
        if (ap.contains("dagger") || ap.contains("rapier")) return SaoUiSounds.EF_WHOOSH_SMALL;
        if (ap.contains("spear") || ap.contains("agony")) return SaoUiSounds.EF_WHOOSH_ROD;
        if (ap.contains("greatsword") || ap.contains("axe") || ap.contains("ng_greatsword")) return isSkill ? SaoUiSounds.EF_WHOOSH_HARD : SaoUiSounds.EF_WHOOSH_HEAVY;
        if (ap.contains("tachi")) return SaoUiSounds.EF_TACHI_SWING;
        if (ap.contains("scythe")) return SaoUiSounds.EF_GIANT_SCYTHE_SWING;
        return SaoUiSounds.EF_WHOOSH_LIGHT;
    }

    private static SoundEvent pickHitSound(net.minecraft.world.item.ItemStack stack, String ap, AttackPhase.StunType stun) {
        if (ap.contains("eviscerate")) return SaoUiSounds.EF_EVISCERATE;
        if (ap.contains("blade_rush")) return SaoUiSounds.EF_BLADE_RUSH;
        if (ap.contains("greatsword") || ap.contains("axe")) {
            return stun == AttackPhase.StunType.KNOCKDOWN ? SaoUiSounds.EF_BLUNT_HARD : SaoUiSounds.EF_BLUNT_HIT;
        }
        return SaoUiSounds.EF_BLADE_HIT;
    }
}
