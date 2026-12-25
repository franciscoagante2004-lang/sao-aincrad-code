package com.aincrad.ui.client;

import com.aincrad.engine.anim.ArticulatedPlayerRenderer;
import com.aincrad.engine.skill.SaoEntityState;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * SAO Anime Combat VFX Renderer (1:1 port from Forge):
 * - Persistent Body Slash Marks glued to the exact limb (Head, Torso, Arms, Legs),
 *   rotating 1:1 with the mob/player's head & limb animations until healed to full HP or death.
 * - Diagonal slash angle & height follow the actual sword swing trajectory.
 * - Tumbling 3D crimson-red polygon triangles + golden/crimson anime impact streaks.
 */
public final class SaoCombatVfxRenderer {
    private enum LimbPart {
        HEAD, TORSO, ARM_R, ARM_L, LEG_R, LEG_L
    }

    private static final class BodySlashMark {
        final int entityId;
        final LimbPart limb;
        final float relY;
        final float centerAngle;
        final float slashTiltRad;
        final float arcSpan;
        final float halfLenY;
        final long createdMs;
        final long seed;
        final boolean isPuncture;
        long fadeStartMs = -1L;

        BodySlashMark(int entityId, LimbPart limb, float relY, float centerAngle, float slashTiltRad,
                      float arcSpan, float halfLenY, long createdMs, long seed, boolean isPuncture) {
            this.entityId = entityId;
            this.limb = limb;
            this.relY = relY;
            this.centerAngle = centerAngle;
            this.slashTiltRad = slashTiltRad;
            this.arcSpan = arcSpan;
            this.halfLenY = halfLenY;
            this.createdMs = createdMs;
            this.seed = seed;
            this.isPuncture = isPuncture;
        }
    }

    private static final class SlashTriangle {
        double x, y, z;
        double vx, vy, vz;
        float size;
        float spin;
        float spinSpeed;
        long createdMs;
        long lifetimeMs;
        boolean bright;

        SlashTriangle(double x, double y, double z, double vx, double vy, double vz,
                      float size, float spin, float spinSpeed, long createdMs, long lifetimeMs, boolean bright) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
            this.size = size;
            this.spin = spin;
            this.spinSpeed = spinSpeed;
            this.createdMs = createdMs;
            this.lifetimeMs = lifetimeMs;
            this.bright = bright;
        }
    }

    private static final class AnimeImpactStreak {
        double x, y, z;
        double vx, vy, vz;
        float length;
        float width;
        long createdMs;
        long lifetimeMs;
        boolean golden;

        AnimeImpactStreak(double x, double y, double z, double vx, double vy, double vz,
                          float length, float width, long createdMs, long lifetimeMs, boolean golden) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
            this.length = length;
            this.width = width;
            this.createdMs = createdMs;
            this.lifetimeMs = lifetimeMs;
            this.golden = golden;
        }
    }

    private static final class ShockwaveRing {
        final double x, y, z;
        final Vec3 normal;
        final float startRadius;
        final float endRadius;
        final float r, g, b;
        final long createdMs;
        final long lifetimeMs;

        ShockwaveRing(double x, double y, double z, Vec3 normal, float startRadius, float endRadius,
                      float r, float g, float b, long createdMs, long lifetimeMs) {
            this.x = x; this.y = y; this.z = z;
            this.normal = normal.lengthSqr() > 1e-5 ? normal.normalize() : new Vec3(0.0, 0.0, 1.0);
            this.startRadius = startRadius;
            this.endRadius = endRadius;
            this.r = r; this.g = g; this.b = b;
            this.createdMs = createdMs;
            this.lifetimeMs = lifetimeMs;
        }
    }

    private static final class ImpactFlashSlash {
        final double x, y, z;
        final Vec3 dir;
        final Vec3 normal;
        final float halfLen;
        final float halfThick;
        final float r, g, b;
        final long createdMs;
        final long lifetimeMs;

        ImpactFlashSlash(double x, double y, double z, Vec3 dir, Vec3 normal, float halfLen, float halfThick,
                         float r, float g, float b, long createdMs, long lifetimeMs) {
            this.x = x; this.y = y; this.z = z;
            this.dir = dir.lengthSqr() > 1e-5 ? dir.normalize() : new Vec3(1.0, 0.4, 0.0).normalize();
            this.normal = normal.lengthSqr() > 1e-5 ? normal.normalize() : new Vec3(0.0, 0.0, 1.0);
            this.halfLen = halfLen;
            this.halfThick = halfThick;
            this.r = r; this.g = g; this.b = b;
            this.createdMs = createdMs;
            this.lifetimeMs = lifetimeMs;
        }
    }

    private static final class DeathShard {
        double x, y, z;
        double vx, vy, vz;
        float size;
        float spin;
        float spinSpeed;
        float r, g, b;
        long createdMs;
        long lifetimeMs;

        DeathShard(double x, double y, double z, double vx, double vy, double vz,
                   float size, float spin, float spinSpeed, float r, float g, float b,
                   long createdMs, long lifetimeMs) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
            this.size = size;
            this.spin = spin;
            this.spinSpeed = spinSpeed;
            this.r = r; this.g = g; this.b = b;
            this.createdMs = createdMs;
            this.lifetimeMs = lifetimeMs;
        }
    }

    private static final Map<UUID, Vec3> LAST_SWING_DIR = new HashMap<>();
    private static final Map<UUID, Vec3> LAST_BLADE_POS = new HashMap<>();
    private static final Map<UUID, Long> LAST_SWING_MS = new HashMap<>();
    private static final Map<Integer, Integer> PREV_HURT_TIME = new HashMap<>();
    private static final Map<Integer, Boolean> PREV_ALIVE = new HashMap<>();
    private static final List<BodySlashMark> SLASH_MARKS = new ArrayList<>();
    private static final List<SlashTriangle> TRIANGLES = new ArrayList<>();
    private static final List<AnimeImpactStreak> IMPACT_STREAKS = new ArrayList<>();
    private static final List<ShockwaveRing> SHOCKWAVE_RINGS = new ArrayList<>();
    private static final List<ImpactFlashSlash> FLASH_SLASHES = new ArrayList<>();
    private static final List<DeathShard> DEATH_SHARDS = new ArrayList<>();
    private static final Random RNG = new Random();

    private static final Map<Integer, Long> EXACT_HIT_COOLDOWN = new HashMap<>();

    private SaoCombatVfxRenderer() {}

    public static void recordBladeSwing(UUID playerId, Vec3 bladeMidWorld, Vec3 swingDelta) {
        if (playerId == null || bladeMidWorld == null) return;
        LAST_BLADE_POS.put(playerId, bladeMidWorld);
        if (swingDelta != null && swingDelta.lengthSqr() > 1e-5) {
            LAST_SWING_DIR.put(playerId, swingDelta);
        }
        LAST_SWING_MS.put(playerId, System.currentTimeMillis());
    }

    public static void spawnExactHitVfx(int entityId, double hitX, double hitY, double hitZ,
                                          float dirX, float dirY, float dirZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entityId);
        if (!(e instanceof LivingEntity victim) || !victim.isAlive()) return;
        long nowMs = System.currentTimeMillis();
        EXACT_HIT_COOLDOWN.put(entityId, nowMs);
        Vec3 exactPos = new Vec3(hitX, hitY, hitZ);
        Vec3 exactDir = new Vec3(dirX, dirY, dirZ);
        spawnHitVfxOnVictim(victim, nowMs, exactPos, exactDir);
    }

    public static void spawnHitSlash(double x, double y, double z, float size, int color) {
    }

    public static void tick(ClientLevel level) {
        if (level == null) return;
        long nowMs = System.currentTimeMillis();

        for (Entity e : level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity le)) continue;
            int id = le.getId();
            boolean aliveNow = le.isAlive() && le.getHealth() > 0.0F;
            boolean wasAlive = PREV_ALIVE.getOrDefault(id, aliveNow);
            if (wasAlive && !aliveNow && !(le instanceof Player)) {
                spawnDeathShatter(le, nowMs);
            }
            PREV_ALIVE.put(id, aliveNow);
            if (!aliveNow) continue;

            int ht = le.hurtTime;
            int prev = PREV_HURT_TIME.getOrDefault(id, 0);
            if (ht > prev && ht >= 7) {
                Long lastExact = EXACT_HIT_COOLDOWN.get(id);
                if (lastExact == null || nowMs - lastExact > 220L) {
                    spawnHitVfxOnVictim(le, nowMs, null, null);
                }
            }
            PREV_HURT_TIME.put(id, ht);
        }

        Iterator<BodySlashMark> it = SLASH_MARKS.iterator();
        while (it.hasNext()) {
            BodySlashMark m = it.next();
            Entity e = level.getEntity(m.entityId);
            if (!(e instanceof LivingEntity le) || !le.isAlive()) {
                it.remove();
                continue;
            }
            boolean fullHp = le.getHealth() >= le.getMaxHealth() - 0.15F;
            long ageMs = nowMs - m.createdMs;
            if (fullHp && ageMs > 1800L) {
                if (m.fadeStartMs < 0L) {
                    m.fadeStartMs = nowMs;
                }
            } else if (!fullHp) {
                m.fadeStartMs = -1L;
            }
            if (m.fadeStartMs > 0L && nowMs - m.fadeStartMs > 650L) {
                it.remove();
            }
        }

        TRIANGLES.removeIf(t -> nowMs - t.createdMs > t.lifetimeMs);
        IMPACT_STREAKS.removeIf(s -> nowMs - s.createdMs > s.lifetimeMs);
        SHOCKWAVE_RINGS.removeIf(r -> nowMs - r.createdMs > r.lifetimeMs);
        FLASH_SLASHES.removeIf(f -> nowMs - f.createdMs > f.lifetimeMs);
        DEATH_SHARDS.removeIf(d -> nowMs - d.createdMs > d.lifetimeMs);
        if (PREV_HURT_TIME.size() > 512) {
            PREV_HURT_TIME.clear();
            PREV_ALIVE.clear();
        }
    }

    private static void spawnHitVfxOnVictim(LivingEntity victim, long nowMs, Vec3 exactHitPos, Vec3 exactSwingDir) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 victimCenter = victim.position().add(0.0, victim.getBbHeight() * 0.55, 0.0);

        Vec3 fromDir = null;
        Vec3 swingDir = (exactSwingDir != null && exactSwingDir.lengthSqr() > 1e-5) ? exactSwingDir : null;
        Vec3 bladeImpactPos = exactHitPos;

        if (victim != mc.player && mc.player != null && victim.distanceToSqr(mc.player) < 64.0) {
            fromDir = mc.player.position().add(0.0, mc.player.getBbHeight() * 0.55, 0.0).subtract(victimCenter);
            Long lastSwing = LAST_SWING_MS.get(mc.player.getUUID());
            if (lastSwing != null && nowMs - lastSwing < 750L) {
                if (swingDir == null) swingDir = LAST_SWING_DIR.get(mc.player.getUUID());
                if (bladeImpactPos == null) bladeImpactPos = LAST_BLADE_POS.get(mc.player.getUUID());
            }
        }
        if (fromDir == null) {
            LivingEntity attacker = victim.getLastHurtByMob();
            if (attacker != null) {
                fromDir = attacker.position().add(0.0, attacker.getBbHeight() * 0.55, 0.0).subtract(victimCenter);
                if (attacker instanceof Player ap) {
                    Long ls = LAST_SWING_MS.get(ap.getUUID());
                    if (ls != null && nowMs - ls < 750L) {
                        if (swingDir == null) swingDir = LAST_SWING_DIR.get(ap.getUUID());
                        if (bladeImpactPos == null) bladeImpactPos = LAST_BLADE_POS.get(ap.getUUID());
                    }
                }
            } else if (mc.player != null && victim != mc.player) {
                fromDir = mc.player.position().subtract(victim.position());
            }
        }
        // Only offset horizontally toward the exact blade impact if it's on the attacker's facing hemisphere (never behind the mob!)
        if (fromDir != null && exactHitPos != null) {
            Vec3 hitDelta = exactHitPos.subtract(victimCenter);
            double horizDot = hitDelta.x * fromDir.x + hitDelta.z * fromDir.z;
            if (horizDot > 0.0 && hitDelta.horizontalDistanceSqr() > 1e-4) {
                fromDir = new Vec3(fromDir.x * 0.45 + hitDelta.x * 0.55, 0.0, fromDir.z * 0.45 + hitDelta.z * 0.55);
            }
        }

        float bodyYawRad = victim.yBodyRot * Mth.DEG_TO_RAD;
        float centerAngle;
        if (fromDir != null && fromDir.horizontalDistanceSqr() > 1e-4) {
            float worldAngle = (float) Math.atan2(fromDir.x, fromDir.z);
            centerAngle = worldAngle + bodyYawRad + (exactHitPos != null ? 0.0F : (RNG.nextFloat() - 0.5F) * 0.25F);
        } else {
            centerAngle = RNG.nextFloat() * Mth.TWO_PI;
        }

        float slashTilt;
        if (swingDir != null && swingDir.lengthSqr() > 1e-5) {
            Vec3 n = swingDir.normalize();
            float horiz = (float) Math.hypot(n.x, n.z);
            float rawTilt = (float) Math.atan2(n.y, Math.max(0.18F, horiz));
            Vec3 rightVec = new Vec3(Math.cos(bodyYawRad), 0.0, Math.sin(bodyYawRad));
            float sideSign = n.dot(rightVec) >= 0.0 ? 1.0F : -1.0F;
            slashTilt = Mth.clamp(rawTilt * sideSign, -1.25F, 1.25F);
            if (Math.abs(slashTilt) < 0.16F) {
                slashTilt = (sideSign >= 0 ? 0.24F : -0.24F);
            }
        } else {
            slashTilt = (RNG.nextBoolean() ? 1.0F : -1.0F) * (0.45F + RNG.nextFloat() * 0.65F);
        }

        int existingForVictim = 0;
        int oldestIdx = -1;
        for (int i = 0; i < SLASH_MARKS.size(); i++) {
            if (SLASH_MARKS.get(i).entityId == victim.getId()) {
                if (oldestIdx < 0) oldestIdx = i;
                existingForVictim++;
            }
        }
        if (existingForVictim >= 10 && oldestIdx >= 0) {
            SLASH_MARKS.remove(oldestIdx);
        }

        float relY;
        if (bladeImpactPos != null && victim.getBbHeight() > 0.2F) {
            float rawRel = (float) ((bladeImpactPos.y - victim.getY()) / victim.getBbHeight());
            float jitter = (exactHitPos != null) ? 0.0F : ((RNG.nextFloat() - 0.5F) * 0.16F);
            relY = Mth.clamp(rawRel + jitter, 0.12F, 0.92F);
        } else {
            relY = 0.25F + RNG.nextFloat() * 0.65F;
        }
        LimbPart limb;
        if (relY >= 0.77F) {
            limb = LimbPart.HEAD;
            relY = Mth.clamp(relY, 0.80F, 0.93F);
        } else if (relY >= 0.40F) {
            limb = LimbPart.TORSO;
            relY = Mth.clamp(relY, 0.42F, 0.72F);
        } else {
            limb = (centerAngle >= 0.0F) ? LimbPart.LEG_R : LimbPart.LEG_L;
            relY = Mth.clamp(relY, 0.10F, 0.36F);
        }

        float arcSpan = (limb == LimbPart.HEAD)
                ? (0.68F + RNG.nextFloat() * 0.22F)
                : (0.86F + RNG.nextFloat() * 0.26F);
        float maxLimbHalfY = (limb == LimbPart.HEAD)
                ? victim.getBbHeight() * 0.08F
                : victim.getBbHeight() * 0.14F;
        float halfLenY = Math.min(maxLimbHalfY, 0.14F + Math.abs(Mth.sin(slashTilt)) * 0.16F);
        boolean isPuncture = isThrustAttack(mc.player) || isThrustAttack(victim.getLastHurtByMob());

        SLASH_MARKS.add(new BodySlashMark(
                victim.getId(), limb, relY, centerAngle, slashTilt, arcSpan, halfLenY,
                nowMs, RNG.nextLong(), isPuncture));

        int count = 12 + RNG.nextInt(6);
        double baseY = victim.getY() + victim.getBbHeight() * relY;
        Vec3 hitSideDir = (fromDir != null && fromDir.horizontalDistanceSqr() > 1e-4)
                ? new Vec3(fromDir.x, 0.0, fromDir.z).normalize()
                : localBoxNormal(centerAngle, getSkinHalfX(victim, relY), getSkinHalfZ(victim, relY), bodyYawRad);

        for (int i = 0; i < count; i++) {
            float s = (i / (float) Math.max(1, count - 1)) * 2.0F - 1.0F;
            float localAng = centerAngle + s * (arcSpan * 0.42F);
            double sy = baseY + s * halfLenY * Mth.sin(slashTilt);
            float ptRelY = Mth.clamp((float) ((sy - victim.getY()) / Math.max(0.2F, victim.getBbHeight())), 0.05F, 0.96F);
            Vec3 surf = localBoxSurfacePoint(localAng, getSkinHalfX(victim, ptRelY), getSkinHalfZ(victim, ptRelY), bodyYawRad);
            double sx = victim.getX() + surf.x;
            double sz = victim.getZ() + surf.z;

            Vec3 outN = hitSideDir.add(surf.normalize().scale(0.45)).normalize();
            double speed = 1.45 + RNG.nextDouble() * 1.45;
            double vx = outN.x * speed + (RNG.nextDouble() - 0.5) * 0.55;
            double vy = 0.35 + RNG.nextDouble() * 0.95;
            double vz = outN.z * speed + (RNG.nextDouble() - 0.5) * 0.55;

            float szTri = 0.042F + RNG.nextFloat() * 0.034F;
            TRIANGLES.add(new SlashTriangle(
                    sx, sy, sz, vx, vy, vz, szTri,
                    RNG.nextFloat() * Mth.TWO_PI,
                    (RNG.nextBoolean() ? 1.0F : -1.0F) * (7.0F + RNG.nextFloat() * 9.0F),
                    nowMs, 580L + RNG.nextInt(260), i % 3 == 0));
        }

        Vec3 driftBase = (swingDir != null && swingDir.lengthSqr() > 1e-4)
                ? swingDir.normalize().scale(0.85)
                : new Vec3(0.0, 0.35, 0.0);
        int streakCount = 10 + RNG.nextInt(5);
        Vec3 hitOrigin = victim.position().add(0.0, victim.getBbHeight() * relY, 0.0);
        for (int i = 0; i < streakCount; i++) {
            double rx = (RNG.nextDouble() - 0.5) * 2.0;
            double ry = (RNG.nextDouble() - 0.35) * 1.6;
            double rz = (RNG.nextDouble() - 0.5) * 2.0;
            Vec3 dir = new Vec3(rx, ry, rz).add(driftBase.scale(0.85));
            if (dir.lengthSqr() < 1e-4) dir = new Vec3(1.0, 0.3, 0.0);
            dir = dir.normalize();
            double speed = 2.6 + RNG.nextDouble() * 3.4;
            boolean golden = (i % 2 == 0);
            IMPACT_STREAKS.add(new AnimeImpactStreak(
                    hitOrigin.x + dir.x * 0.22,
                    hitOrigin.y + dir.y * 0.18,
                    hitOrigin.z + dir.z * 0.22,
                    dir.x * speed, dir.y * speed, dir.z * speed,
                    0.26F + RNG.nextFloat() * 0.30F,
                    golden ? 0.011F : 0.016F,
                    nowMs, 210L + RNG.nextInt(150), golden));
        }

        // Expanding anime shockwave ring + crisp white-gold impact flash slash (from reference video!)
        Vec3 ringPos = hitOrigin.add(hitSideDir.scale(Math.max(0.28, victim.getBbWidth() * 0.45)));
        boolean skillHit = mc.player != null && SaoEntityState.get(mc.player).activePhase != null
                && SaoEntityState.get(mc.player).activePhase.cooldownTicks > 0;
        float rr = skillHit ? 0.55F : 1.00F;
        float rg = skillHit ? 0.94F : 0.93F;
        float rb = skillHit ? 1.00F : 0.68F;
        SHOCKWAVE_RINGS.add(new ShockwaveRing(
                ringPos.x, ringPos.y, ringPos.z, hitSideDir,
                0.18F, Math.max(0.95F, victim.getBbWidth() * 1.15F),
                rr, rg, rb, nowMs, 210L));

        Vec3 flashDir = (swingDir != null && swingDir.lengthSqr() > 1e-4)
                ? swingDir.normalize()
                : new Vec3(-hitSideDir.z, Mth.sin(slashTilt), hitSideDir.x).normalize();
        FLASH_SLASHES.add(new ImpactFlashSlash(
                ringPos.x, ringPos.y, ringPos.z, flashDir, hitSideDir,
                0.78F + victim.getBbWidth() * 0.35F, 0.042F,
                1.00F, skillHit ? 0.98F : 0.95F, skillHit ? 1.00F : 0.78F,
                nowMs, 165L));
    }

    private static void spawnDeathShatter(LivingEntity victim, long nowMs) {
        Vec3 center = victim.position().add(0.0, victim.getBbHeight() * 0.5, 0.0);
        int shardCount = 26 + RNG.nextInt(10);
        for (int i = 0; i < shardCount; i++) {
            double ox = (RNG.nextDouble() - 0.5) * victim.getBbWidth() * 0.85;
            double oy = (RNG.nextDouble() - 0.5) * victim.getBbHeight() * 0.75;
            double oz = (RNG.nextDouble() - 0.5) * victim.getBbWidth() * 0.85;
            double vx = (RNG.nextDouble() - 0.5) * 1.8;
            double vy = 0.7 + RNG.nextDouble() * 1.9;
            double vz = (RNG.nextDouble() - 0.5) * 1.8;
            boolean cyan = (i % 3 == 0);
            float r = cyan ? 0.65F : 0.92F;
            float g = cyan ? 0.94F : 0.96F;
            float b = 1.00F;
            DEATH_SHARDS.add(new DeathShard(
                    center.x + ox, center.y + oy, center.z + oz,
                    vx, vy, vz,
                    0.048F + RNG.nextFloat() * 0.045F,
                    RNG.nextFloat() * Mth.TWO_PI,
                    (RNG.nextBoolean() ? 1.0F : -1.0F) * (5.0F + RNG.nextFloat() * 7.0F),
                    r, g, b, nowMs, 650L + RNG.nextInt(320)));
        }
    }

    public static void renderWorld(PoseStack poseStack, Camera camera, Vec3 camPos, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        if (SLASH_MARKS.isEmpty() && TRIANGLES.isEmpty() && IMPACT_STREAKS.isEmpty()
                && SHOCKWAVE_RINGS.isEmpty() && FLASH_SLASHES.isEmpty() && DEATH_SHARDS.isEmpty()) return;

        long nowMs = System.currentTimeMillis();
        boolean firstPerson = mc.options.getCameraType().isFirstPerson();

        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(CoreShaders.POSITION_COLOR);

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = poseStack.last().pose();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        boolean any = false;

        // 1. Persistent skin-hugging red slash marks moving 1:1 with head & limbs!
        for (BodySlashMark m : SLASH_MARKS) {
            Entity e = level.getEntity(m.entityId);
            if (!(e instanceof LivingEntity le) || !le.isAlive()) continue;
            if (le == mc.player && firstPerson) continue;

            float fadeIn = Mth.clamp((nowMs - m.createdMs) / 70.0F, 0.0F, 1.0F);
            float fadeOut = 1.0F;
            if (m.fadeStartMs > 0L) {
                fadeOut = Mth.clamp(1.0F - (nowMs - m.fadeStartMs) / 650.0F, 0.0F, 1.0F);
            }
            float pulse = 0.88F + 0.12F * Mth.sin(((nowMs - m.createdMs) % 1400L) / 1400.0F * Mth.TWO_PI);
            float alpha = fadeIn * fadeOut * fadeOut * pulse;
            if (alpha <= 0.02F) continue;
            any = true;

            Vec3 pos = le.getPosition(partialTick);
            float bodyYawDeg = Mth.rotLerp(partialTick, le.yBodyRotO, le.yBodyRot);
            float bodyYawRad = bodyYawDeg * Mth.DEG_TO_RAD;
            float headYawDeg = Mth.rotLerp(partialTick, le.yHeadRotO, le.yHeadRot);
            float headPitchDeg = le.getViewXRot(partialTick);
            float entityH = Math.max(0.25F, le.getBbHeight());
            float scaleH = entityH / 1.80F;

            // If victim is an articulated player, grab exact animated 20-joint bone matrix!
            Matrix4f jointSkinMat = null;
            if (le instanceof Player p) {
                String jName = switch (m.limb) {
                    case HEAD -> "Head";
                    case ARM_R -> "Arm_R";
                    case ARM_L -> "Arm_L";
                    case LEG_R -> "Thigh_R";
                    case LEG_L -> "Thigh_L";
                    case TORSO -> "Chest";
                };
                jointSkinMat = ArticulatedPlayerRenderer.getJointSkinMatrix(p, jName);
            }

            double minLimbY = switch (m.limb) {
                case HEAD -> entityH * 0.77;
                case TORSO, ARM_R, ARM_L -> entityH * 0.40;
                case LEG_R, LEG_L -> entityH * 0.04;
            };
            double maxLimbY = switch (m.limb) {
                case HEAD -> entityH * 0.96;
                case TORSO, ARM_R, ARM_L -> entityH * 0.74;
                case LEG_R, LEG_L -> entityH * 0.37;
            };
            double pivX = switch (m.limb) {
                case ARM_R -> -0.375 * scaleH;
                case ARM_L ->  0.375 * scaleH;
                case LEG_R -> -0.125 * scaleH;
                case LEG_L ->  0.125 * scaleH;
                default -> 0.0;
            };
            double pivY = switch (m.limb) {
                case HEAD -> 1.50 * scaleH;
                case ARM_R, ARM_L -> 1.375 * scaleH;
                case LEG_R, LEG_L, TORSO -> 0.75 * scaleH;
            };

            float limbSwing = le.walkAnimation.position(partialTick);
            float limbSwingAmt = le.walkAnimation.speed(partialTick);
            float vanillaLimbPitch = switch (m.limb) {
                case LEG_R ->  Mth.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmt;
                case LEG_L -> -Mth.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmt;
                case ARM_R -> -Mth.cos(limbSwing * 0.6662F + Mth.PI) * 1.2F * limbSwingAmt;
                case ARM_L ->  Mth.cos(limbSwing * 0.6662F + Mth.PI) * 1.2F * limbSwingAmt;
                default -> 0.0F;
            };

            final int segs = 18;
            Vec3[] pts = new Vec3[segs + 1];
            Vec3[] norms = new Vec3[segs + 1];
            double localCenterY = Mth.clamp(entityH * m.relY, minLimbY + 0.03, maxLimbY - 0.03);
            Vector3f tmpV = new Vector3f();
            Vector3f tmpN = new Vector3f();

            for (int i = 0; i <= segs; i++) {
                float u = (i / (float) segs) * 2.0F - 1.0F;
                float localAng = m.centerAngle + u * (m.arcSpan * 0.5F);
                double ly = Mth.clamp(localCenterY + u * m.halfLenY * Mth.sin(m.slashTiltRad), minLimbY, maxLimbY);
                float ptRelY = Mth.clamp((float) (ly / entityH), 0.04F, 0.96F);
                float hx = (m.limb == LimbPart.ARM_R || m.limb == LimbPart.ARM_L || m.limb == LimbPart.LEG_R || m.limb == LimbPart.LEG_L)
                        ? 0.125F * scaleH + getArmorInflationAt(le, ptRelY)
                        : getSkinHalfX(le, ptRelY);
                float hz = (m.limb == LimbPart.ARM_R || m.limb == LimbPart.ARM_L || m.limb == LimbPart.LEG_R || m.limb == LimbPart.LEG_L)
                        ? 0.125F * scaleH + getArmorInflationAt(le, ptRelY)
                        : getSkinHalfZ(le, ptRelY);

                double dx = Math.sin(localAng);
                double dz = Math.cos(localAng);
                double tx = Math.abs(dx) > 1e-5 ? (hx / Math.abs(dx)) : 1e9;
                double tz = Math.abs(dz) > 1e-5 ? (hz / Math.abs(dz)) : 1e9;
                double dist = Math.min(tx, tz);
                double lx = dx * dist;
                double lz = dz * dist;
                double lnx = (tx < tz) ? Math.signum(dx) : 0.0;
                double lnz = (tx < tz) ? 0.0 : Math.signum(dz);

                if (jointSkinMat != null) {
                    // Bind pose in biped.json: EF (+X right, +Y forward, +Z up)
                    tmpV.set((float) (-lx / 0.9375), (float) (-lz / 0.9375), (float) ((ly / scaleH) / 0.9375));
                    jointSkinMat.transformPosition(tmpV);
                    // Rx(-90) -> (x, z, -y) * 0.9375
                    double mx = tmpV.x * 0.9375;
                    double my = tmpV.z * 0.9375;
                    double mz = -tmpV.y * 0.9375;
                    float efRad = (180.0F - bodyYawDeg) * Mth.DEG_TO_RAD;
                    double efCos = Math.cos(efRad), efSin = Math.sin(efRad);
                    pts[i] = new Vec3(
                            pos.x + mx * efCos + mz * efSin,
                            pos.y + my,
                            pos.z - mx * efSin + mz * efCos);

                    tmpN.set((float) -lnx, (float) -lnz, 0.0F);
                    jointSkinMat.transformDirection(tmpN);
                    double nmx = tmpN.x, nmy = tmpN.z, nmz = -tmpN.y;
                    norms[i] = new Vec3(
                            nmx * efCos + nmz * efSin,
                            nmy,
                            -nmx * efSin + nmz * efCos).normalize();
                } else {
                    boolean isHumanoid = (le instanceof Player) || (le.getBbHeight() > le.getBbWidth() * 2.0F);
                    double effPivX = isHumanoid ? pivX : 0.0;
                    double effPivY = isHumanoid ? pivY : (entityH * 0.50);
                    double rx = lx;
                    double ry = ly - effPivY;
                    double rz = lz;
                    double rnx = lnx, rny = 0.0, rnz = lnz;

                    float pitchRad = (m.limb == LimbPart.HEAD) ? (headPitchDeg * Mth.DEG_TO_RAD) : (isHumanoid ? vanillaLimbPitch : 0.0F);
                    if (Math.abs(pitchRad) > 1e-4F) {
                        double pc = Math.cos(pitchRad), ps = Math.sin(pitchRad);
                        double ny = ry * pc - rz * ps;
                        double nz = ry * ps + rz * pc;
                        ry = ny; rz = nz;
                        double nny = rny * pc - rnz * ps;
                        double nnz = rny * ps + rnz * pc;
                        rny = nny; rnz = nnz;
                    }

                    double worldYawRad = (m.limb == LimbPart.HEAD) ? (headYawDeg * Mth.DEG_TO_RAD) : bodyYawRad;
                    double cos = Math.cos(worldYawRad), sin = Math.sin(worldYawRad);
                    double bCos = Math.cos(bodyYawRad), bSin = Math.sin(bodyYawRad);
                    double wx = effPivX * bCos + (rx * cos - rz * sin);
                    double wz = effPivX * bSin + (rx * sin + rz * cos);
                    pts[i] = new Vec3(pos.x + wx, pos.y + effPivY + ry, pos.z + wz);
                    norms[i] = new Vec3(rnx * cos - rnz * sin, rny, rnx * sin + rnz * cos).normalize();
                }
            }

            if (m.isPuncture) {
                int mid = segs / 2;
                drawPuncturePoint(buf, mat, pts[mid], norms[mid], 0.060F, 1.00F, 0.05F, 0.09F, alpha * 0.45F);
                drawPuncturePoint(buf, mat, pts[mid], norms[mid], 0.032F, 1.00F, 0.14F, 0.20F, alpha * 0.88F);
                drawPuncturePoint(buf, mat, pts[mid], norms[mid], 0.014F, 1.00F, 0.84F, 0.90F, alpha * 0.96F);
            } else {
                drawSlashRibbon(buf, mat, pts, norms, 0.036F, 1.00F, 0.05F, 0.09F, alpha * 0.45F);
                drawSlashRibbon(buf, mat, pts, norms, 0.017F, 1.00F, 0.14F, 0.20F, alpha * 0.88F);
                drawSlashRibbon(buf, mat, pts, norms, 0.006F, 1.00F, 0.84F, 0.90F, alpha * 0.96F);
            }

            Random sr = new Random(m.seed);
            float tSec = (nowMs - m.createdMs) / 1000.0F;
            for (int k = 0; k < 6; k++) {
                float u = sr.nextFloat();
                int idx = Math.min(segs - 1, (int) (u * segs));
                Vec3 sp = pts[idx].lerp(pts[idx + 1], (u * segs) - idx)
                        .add(norms[idx].scale(0.006 + sr.nextFloat() * 0.012))
                        .add(0.0, (sr.nextFloat() - 0.5F) * 0.035, 0.0);
                float spSz = (0.010F + sr.nextFloat() * 0.010F) * (0.65F + 0.35F * Mth.sin(tSec * 14.0F + k * 2.3F));
                float sa = alpha * 0.88F;
                Vec3 side = new Vec3(norms[idx].z, 0.0, -norms[idx].x).scale(spSz);
                Vec3 up = new Vec3(0.0, spSz, 0.0);
                tri3d(buf, mat, sp.add(up), sp.add(side), sp.subtract(side), 1.0F, 0.35F, 0.40F, sa, sa, sa);
                tri3d(buf, mat, sp.subtract(up), sp.subtract(side), sp.add(side), 1.0F, 0.14F, 0.18F, sa, sa, sa);
            }
        }

        // 2. Tumbling 3D crimson-red SAO polygon triangles
        for (SlashTriangle tr : TRIANGLES) {
            float dt = (nowMs - tr.createdMs) / 1000.0F;
            float p = Mth.clamp((nowMs - tr.createdMs) / (float) tr.lifetimeMs, 0.0F, 1.0F);
            float alpha = (1.0F - p) * (1.0F - p * 0.35F);
            if (alpha <= 0.02F) continue;
            any = true;

            double px = tr.x + tr.vx * dt;
            double py = tr.y + tr.vy * dt - 1.10 * dt * dt;
            double pz = tr.z + tr.vz * dt;
            float ang = tr.spin + tr.spinSpeed * dt;
            float pitch = ang * 0.73F;
            float cs = Mth.cos(ang) * tr.size;
            float sn = Mth.sin(ang) * tr.size;
            float cp = Mth.cos(pitch) * tr.size;
            float sp = Mth.sin(pitch) * tr.size;

            float cr = 1.00F;
            float cg = tr.bright ? 0.65F : 0.08F;
            float cb = tr.bright ? 0.72F : 0.14F;

            Vec3 a = new Vec3(px + sp * 0.5F, py + cp, pz - sp * 0.4F);
            Vec3 b = new Vec3(px + cs, py - cp * 0.6F, pz + sn);
            Vec3 c = new Vec3(px - sn, py - cp * 0.5F, pz + cs);
            tri3d(buf, mat, a, b, c, cr, cg, cb, alpha, alpha, alpha);
        }

        // 3. Sharp golden & crimson anime impact streaks
        for (AnimeImpactStreak st : IMPACT_STREAKS) {
            float dt = (nowMs - st.createdMs) / 1000.0F;
            float p = Mth.clamp((nowMs - st.createdMs) / (float) st.lifetimeMs, 0.0F, 1.0F);
            float alpha = (1.0F - p) * (1.0F - p * 0.25F);
            if (alpha <= 0.02F) continue;
            any = true;

            Vec3 head = new Vec3(st.x + st.vx * dt, st.y + st.vy * dt, st.z + st.vz * dt);
            Vec3 vel = new Vec3(st.vx, st.vy, st.vz);
            if (vel.lengthSqr() < 1e-5) continue;
            Vec3 dir = vel.normalize();
            Vec3 tail = head.subtract(dir.scale(st.length * (1.0F - p * 0.35F)));
            Vec3 mid = head.lerp(tail, 0.42);

            Vec3 toCam = camPos.subtract(mid);
            Vec3 side = dir.cross(toCam);
            if (side.lengthSqr() < 1e-6) side = dir.cross(new Vec3(0.0, 1.0, 0.0));
            side = side.normalize().scale(st.width * (1.0F - p * 0.3F));

            float cr = 1.00F;
            float cg = st.golden ? 0.80F : 0.14F;
            float cb = st.golden ? 0.24F : 0.20F;

            tri3d(buf, mat, head, mid.add(side), mid.subtract(side), cr, cg, cb, alpha, alpha * 0.95F, alpha * 0.95F);
            tri3d(buf, mat, tail, mid.subtract(side), mid.add(side), cr, cg, cb, alpha * 0.15F, alpha * 0.95F, alpha * 0.95F);
        }

        // 4. Expanding anime impact shockwave rings
        for (ShockwaveRing ring : SHOCKWAVE_RINGS) {
            float t = Mth.clamp((nowMs - ring.createdMs) / (float) ring.lifetimeMs, 0.0F, 1.0F);
            float ease = 1.0F - (1.0F - t) * (1.0F - t);
            float radius = Mth.lerp(ease, ring.startRadius, ring.endRadius);
            float thick = Mth.lerp(t, 0.085F, 0.015F);
            float alpha = (1.0F - t) * (1.0F - t) * 0.92F;
            if (alpha <= 0.02F) continue;
            any = true;

            Vec3 upRef = Math.abs(ring.normal.y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
            Vec3 u = ring.normal.cross(upRef).normalize();
            Vec3 v = u.cross(ring.normal).normalize();
            Vec3 center = new Vec3(ring.x, ring.y, ring.z);
            int segs = 24;
            for (int i = 0; i < segs; i++) {
                float a0 = (i / (float) segs) * Mth.TWO_PI;
                float a1 = ((i + 1) / (float) segs) * Mth.TWO_PI;
                Vec3 dir0 = u.scale(Mth.cos(a0)).add(v.scale(Mth.sin(a0)));
                Vec3 dir1 = u.scale(Mth.cos(a1)).add(v.scale(Mth.sin(a1)));
                Vec3 in0 = center.add(dir0.scale(Math.max(0.02F, radius - thick)));
                Vec3 out0 = center.add(dir0.scale(radius + thick));
                Vec3 in1 = center.add(dir1.scale(Math.max(0.02F, radius - thick)));
                Vec3 out1 = center.add(dir1.scale(radius + thick));
                tri3d(buf, mat, in0, out0, out1, ring.r, ring.g, ring.b, alpha * 0.2F, alpha, alpha);
                tri3d(buf, mat, in0, out1, in1, ring.r, ring.g, ring.b, alpha * 0.2F, alpha, alpha * 0.2F);
            }
        }

        // 5. Crisp white-gold flash slash across the exact hit point
        for (ImpactFlashSlash fl : FLASH_SLASHES) {
            float t = Mth.clamp((nowMs - fl.createdMs) / (float) fl.lifetimeMs, 0.0F, 1.0F);
            float alpha = (1.0F - t) * 0.96F;
            if (alpha <= 0.02F) continue;
            any = true;

            Vec3 center = new Vec3(fl.x, fl.y, fl.z);
            float len = fl.halfLen * (0.65F + 0.55F * t);
            float th = fl.halfThick * (1.0F - t * 0.7F);
            Vec3 side = fl.dir.cross(fl.normal);
            if (side.lengthSqr() < 1e-5) side = new Vec3(0.0, 1.0, 0.0);
            side = side.normalize().scale(th);
            Vec3 pStart = center.subtract(fl.dir.scale(len));
            Vec3 pEnd = center.add(fl.dir.scale(len));
            Vec3 mA = center.add(side);
            Vec3 mB = center.subtract(side);
            tri3d(buf, mat, pStart, mA, mB, fl.r, fl.g, fl.b, 0.0F, alpha, alpha);
            tri3d(buf, mat, pEnd, mB, mA, fl.r, fl.g, fl.b, 0.0F, alpha, alpha);
        }

        // 6. SAO Death Shatter polygons
        for (DeathShard ds : DEATH_SHARDS) {
            float t = Mth.clamp((nowMs - ds.createdMs) / (float) ds.lifetimeMs, 0.0F, 1.0F);
            float ageSec = (nowMs - ds.createdMs) / 1000.0F;
            double sx = ds.x + ds.vx * ageSec * 0.75;
            double sy = ds.y + ds.vy * ageSec * 0.85;
            double sz = ds.z + ds.vz * ageSec * 0.75;
            float alpha = (1.0F - t) * (1.0F - t) * 0.92F;
            if (alpha <= 0.02F) continue;
            any = true;

            float ang = ds.spin + ds.spinSpeed * ageSec;
            float szNow = ds.size * (1.0F - t * 0.45F);
            Vec3 c = new Vec3(sx, sy, sz);
            Vec3 p0 = c.add(Mth.cos(ang) * szNow, Mth.sin(ang * 0.7F) * szNow, Mth.sin(ang) * szNow);
            Vec3 p1 = c.add(Mth.cos(ang + 2.094F) * szNow, Mth.sin(ang * 0.7F + 1.5F) * szNow, Mth.sin(ang + 2.094F) * szNow);
            Vec3 p2 = c.add(Mth.cos(ang + 4.188F) * szNow, Mth.sin(ang * 0.7F + 3.0F) * szNow, Mth.sin(ang + 4.188F) * szNow);
            tri3d(buf, mat, p0, p1, p2, ds.r, ds.g, ds.b, alpha, alpha * 0.85F, alpha * 0.7F);
        }

        if (any) {
            var mesh = buf.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        }
        poseStack.popPose();

        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static float getArmorInflationAt(LivingEntity le, float relY) {
        if (relY >= 0.74F) {
            return !le.getItemBySlot(EquipmentSlot.HEAD).isEmpty() ? 0.095F : 0.012F;
        }
        if (relY >= 0.39F) {
            return !le.getItemBySlot(EquipmentSlot.CHEST).isEmpty() ? 0.095F : 0.012F;
        }
        if (relY >= 0.16F) {
            return !le.getItemBySlot(EquipmentSlot.LEGS).isEmpty() ? 0.068F : 0.012F;
        }
        return !le.getItemBySlot(EquipmentSlot.FEET).isEmpty() ? 0.092F : 0.012F;
    }

    private static float getSkinHalfX(LivingEntity le, float relY) {
        boolean humanoid = (le instanceof Player) || (le.getBbHeight() > le.getBbWidth() * 2.0F);
        float base = !humanoid
                ? Math.max(0.22F, le.getBbWidth() * 0.45F)
                : Math.min(0.245F, le.getBbWidth() * 0.415F);
        return base + getArmorInflationAt(le, relY);
    }

    private static float getSkinHalfZ(LivingEntity le, float relY) {
        boolean humanoid = (le instanceof Player) || (le.getBbHeight() > le.getBbWidth() * 2.0F);
        float base;
        if (!humanoid) {
            base = Math.max(0.22F, le.getBbWidth() * 0.45F);
        } else if (relY >= 0.74F) {
            base = Math.min(0.245F, le.getBbWidth() * 0.415F);
        } else {
            base = Math.min(0.123F, le.getBbWidth() * 0.210F);
        }
        return base + getArmorInflationAt(le, relY);
    }

    private static Vec3 localBoxSurfacePoint(float localAng, float hx, float hz, float bodyYawRad) {
        double dx = Math.sin(localAng);
        double dz = Math.cos(localAng);
        double tx = Math.abs(dx) > 1e-5 ? (hx / Math.abs(dx)) : 1e9;
        double tz = Math.abs(dz) > 1e-5 ? (hz / Math.abs(dz)) : 1e9;
        double dist = Math.min(tx, tz);
        double lx = dx * dist;
        double lz = dz * dist;
        double cos = Math.cos(bodyYawRad);
        double sin = Math.sin(bodyYawRad);
        return new Vec3(lx * cos - lz * sin, 0.0, lx * sin + lz * cos);
    }

    private static Vec3 localBoxNormal(float localAng, float hx, float hz, float bodyYawRad) {
        double dx = Math.sin(localAng);
        double dz = Math.cos(localAng);
        double tx = Math.abs(dx) > 1e-5 ? (hx / Math.abs(dx)) : 1e9;
        double tz = Math.abs(dz) > 1e-5 ? (hz / Math.abs(dz)) : 1e9;
        double lnx = (tx < tz) ? Math.signum(dx) : 0.0;
        double lnz = (tx < tz) ? 0.0 : Math.signum(dz);
        double cos = Math.cos(bodyYawRad);
        double sin = Math.sin(bodyYawRad);
        return new Vec3(lnx * cos - lnz * sin, 0.0, lnx * sin + lnz * cos);
    }

    private static boolean isThrustAttack(LivingEntity attacker) {
        if (attacker == null) return false;
        SaoEntityState st = SaoEntityState.get(attacker);
        if (st.activeClip != null && st.activeClip.name != null) {
            String n = st.activeClip.name;
            return n.contains("rapier_auto1")
                    || n.contains("rapier_auto4")
                    || n.contains("rapier_dash")
                    || n.contains("rapier_airslash")
                    || n.contains("rapier_skill_linear")
                    || n.contains("rapier_skill_star_splash")
                    || n.contains("heartpiercer");
        }
        return false;
    }

    private static void drawPuncturePoint(BufferBuilder buf, Matrix4f mat, Vec3 center, Vec3 normal,
                                          float radius, float r, float g, float b, float a) {
        Vec3 upRef = Math.abs(normal.y) > 0.92 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 uAxis = normal.cross(upRef).normalize().scale(radius);
        Vec3 vAxis = uAxis.cross(normal).normalize().scale(radius);
        Vec3 c = center.add(normal.scale(0.008));
        Vec3 p0 = c.add(uAxis);
        Vec3 p1 = c.add(vAxis);
        Vec3 p2 = c.subtract(uAxis);
        Vec3 p3 = c.subtract(vAxis);
        tri3d(buf, mat, p0, p1, p2, r, g, b, a, a, a);
        tri3d(buf, mat, p0, p2, p3, r, g, b, a, a, a);
    }

    private static void drawSlashRibbon(BufferBuilder buf, Matrix4f mat, Vec3[] pts, Vec3[] norms,
                                        float halfWidth, float r, float g, float b, float a) {
        int segs = pts.length - 1;
        for (int i = 0; i < segs; i++) {
            float t0 = i / (float) segs;
            float t1 = (i + 1) / (float) segs;
            float w0 = halfWidth * Mth.sin(t0 * Mth.PI);
            float w1 = halfWidth * Mth.sin(t1 * Mth.PI);

            Vec3 seg = pts[i + 1].subtract(pts[i]);
            if (seg.lengthSqr() < 1e-6) continue;
            Vec3 perp = seg.cross(norms[i]);
            if (perp.lengthSqr() < 1e-6) perp = new Vec3(0.0, 1.0, 0.0);
            perp = perp.normalize();

            Vec3 pA0 = pts[i].add(norms[i].scale(0.010));
            Vec3 pA1 = pts[i + 1].add(norms[i + 1].scale(0.010));
            Vec3 a0 = pA0.add(perp.scale(w0));
            Vec3 b0 = pA0.subtract(perp.scale(w0));
            Vec3 a1 = pA1.add(perp.scale(w1));
            Vec3 b1 = pA1.subtract(perp.scale(w1));

            tri3d(buf, mat, b0, a0, a1, r, g, b, a, a, a);
            tri3d(buf, mat, b0, a1, b1, r, g, b, a, a, a);
        }
    }

    private static void tri3d(BufferBuilder buf, Matrix4f mat,
                              Vec3 p0, Vec3 p1, Vec3 p2,
                              float r, float g, float b,
                              float a0, float a1, float a2) {
        buf.addVertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).setColor(r, g, b, a0);
        buf.addVertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, a1);
        buf.addVertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, a2);
    }
}
