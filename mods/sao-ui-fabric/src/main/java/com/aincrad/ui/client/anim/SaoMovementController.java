package com.aincrad.ui.client.anim;

import com.aincrad.ui.SaoUiFabricClient;
import com.aincrad.ui.SaoUiSounds;
import com.aincrad.ui.client.SaoCameraController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Full SAO: Aincrad Movement Controller (ParCool + Directional SAO Dashes) for Forge 1.20.1:
 * - Directional SAO Dash (Forward / Back / Left / Right) with wind-streak & vulto afterimage VFX
 * - Tuned ParCool Parkour:
 *   - Slide (Sprint + Shift -> glides smoothly 4-5 blocks) & Cat Leap (Space during Slide)
 *   - Vault (Sprint + Space into 1-block obstacle)
 *   - SkyDive (high-altitude fall >= 4 blocks -> head-first dive)
 *   - Breakfall Roll (Shift on landing from >= 4 blocks) & Hard-Landing recovery slowdown
 *   - Cling to Cliff & Climb Up / Directional Ledge Jump
 *   - Horizontal Wall Run Left / Right (fixed sides + weapon-aware arms)
 *   - Wall Slide & Wall Jump (ONLY on 2nd Space press when already attached to a wall!)
 *   - Prone Crawl toggle (B key)
 */
public final class SaoMovementController {
    public enum ActiveAction {
        NONE,
        DASH_FORWARD, DASH_BACK, DASH_LEFT, DASH_RIGHT,
        PARCOOL_VAULT, PARCOOL_SLIDE, PARCOOL_WALL_JUMP, PARCOOL_CLIMB_UP,
        PARCOOL_CAT_LEAP, PARCOOL_CRAWL, PARCOOL_WALL_SLIDE,
        PARCOOL_WALL_RUN_LEFT, PARCOOL_WALL_RUN_RIGHT, PARCOOL_CLING, PARCOOL_SKYDIVE
    }

    private static ActiveAction activeAction = ActiveAction.NONE;
    private static long actionStartMs = 0L;
    private static float actionDurationSec = 0.45F;

    private static boolean crawling = false;
    private static boolean clinging = false;
    private static boolean wallSliding = false;
    private static int wallRunDir = 0; // -1 = left wall, +1 = right wall
    private static int wallRunTicks = 0;
    private static int slideTicks = 0;
    private static Vec3 slideDir = Vec3.ZERO;
    private static int hardLandSlowTicks = 0;
    private static int dashTicks = 0;
    private static Vec3 dashDir = Vec3.ZERO;
    private static int dashCooldown = 0;
    private static int vaultCooldown = 0;
    private static int slideCooldown = 0;
    private static int wallJumpCooldown = 0;
    private static int clingCooldown = 0;

    private static boolean wasOnGround = true;
    private static boolean wasSneakDown = false;
    private static boolean wasJumpDown = false;
    private static double peakAirY = Double.NEGATIVE_INFINITY;
    private static boolean skydiving = false;

    private SaoMovementController() {}

    public static ActiveAction getActiveAction() {
        if (activeAction != ActiveAction.NONE && !isLooping(activeAction)) {
            float elapsed = (System.currentTimeMillis() - actionStartMs) / 1000.0F;
            if (elapsed >= actionDurationSec) {
                activeAction = ActiveAction.NONE;
            }
        }
        return activeAction;
    }

    public static float getActionProgress() {
        if (activeAction == ActiveAction.NONE) return 0.0F;
        float elapsed = (System.currentTimeMillis() - actionStartMs) / 1000.0F;
        return Math.min(1.0F, Math.max(0.0F, elapsed / Math.max(0.05F, actionDurationSec)));
    }

    public static boolean isLooping(ActiveAction a) {
        return a == ActiveAction.PARCOOL_CRAWL
                || a == ActiveAction.PARCOOL_WALL_SLIDE
                || a == ActiveAction.PARCOOL_WALL_RUN_LEFT
                || a == ActiveAction.PARCOOL_WALL_RUN_RIGHT
                || a == ActiveAction.PARCOOL_CLING
                || a == ActiveAction.PARCOOL_SKYDIVE;
    }

    public static boolean isDashActive() {
        ActiveAction a = getActiveAction();
        return a == ActiveAction.DASH_FORWARD || a == ActiveAction.DASH_BACK
                || a == ActiveAction.DASH_LEFT || a == ActiveAction.DASH_RIGHT;
    }

    private static void playAction(ActiveAction action, float durationSec) {
        activeAction = action;
        actionStartMs = System.currentTimeMillis();
        actionDurationSec = durationSec;
    }

    public static void tick(Minecraft mc, Player player) {
        if (mc.screen != null || player.getAbilities().flying || player.isSwimming()
                || player.isPassenger() || player.onClimbable()) {
            resetContinuous();
            return;
        }

        var engState = com.aincrad.engine.skill.SaoEntityState.get(player);
        boolean fwdDown = mc.options.keyUp.isDown();
        boolean backDown = mc.options.keyDown.isDown();
        boolean leftDown = mc.options.keyLeft.isDown();
        boolean rightDown = mc.options.keyRight.isDown();

        if (dashCooldown > 0) dashCooldown--;
        // 0. SAO DIRECTIONAL DASH (Left Alt / V) — can cancel attack recovery into dodge
        while (SaoUiFabricClient.DASH_KEY.consumeClick()) {
            if (dashCooldown == 0 && !crawling && engState.canDefenseCancel()) {
                if (engState.activePhase != null) engState.cancelAttackForDefense();
                triggerDash(mc, player, fwdDown, backDown, leftDown, rightDown);
            }
        }

        if (engState.isInaction()) {
            resetContinuous();
            return;
        }
        if (vaultCooldown > 0) vaultCooldown--;
        if (slideCooldown > 0) slideCooldown--;
        if (wallJumpCooldown > 0) wallJumpCooldown--;
        if (clingCooldown > 0) clingCooldown--;

        boolean onGround = player.onGround();
        boolean sneakDown = mc.options.keyShift.isDown();
        boolean jumpDown = mc.options.keyJump.isDown();
        boolean sneakPressed = sneakDown && !wasSneakDown;
        boolean jumpPressed = jumpDown && !wasJumpDown;

        if (dashTicks > 0) {
            dashTicks--;
            if (dashDir.lengthSqr() > 1e-4) {
                float t = dashTicks / 10.0F;
                double spd = (0.28 + 0.48 * t) * getDashSpeedScale();
                player.setDeltaMovement(dashDir.x * spd, Math.max(player.getDeltaMovement().y, -0.05), dashDir.z * spd);
            }
        }

        // Track peak airborne height
        if (!onGround) {
            if (wasOnGround) {
                peakAirY = player.getY();
            } else if (player.getY() > peakAirY) {
                peakAirY = player.getY();
            }
        }

        // Toggle Prone Crawl (B key)
        while (SaoUiFabricClient.CRAWL_KEY.consumeClick()) {
            crawling = !crawling;
            if (crawling) {
                playAction(ActiveAction.PARCOOL_CRAWL, 1.0F);
            } else {
                activeAction = ActiveAction.NONE;
            }
        }

        if (crawling) {
            if (!onGround && player.getDeltaMovement().y < -0.3) {
                crawling = false;
                activeAction = ActiveAction.NONE;
            } else if (activeAction != ActiveAction.PARCOOL_CRAWL) {
                playAction(ActiveAction.PARCOOL_CRAWL, 1.0F);
            }
            wasOnGround = onGround;
            wasSneakDown = sneakDown;
            wasJumpDown = jumpDown;
            return;
        }

        // Active Slide glide + Cat Leap cancel
        if (slideTicks > 0) {
            slideTicks--;
            if (jumpPressed) {
                slideTicks = 0;
                Vec3 look = flatForward(player);
                player.setDeltaMovement(look.x * 0.92, 0.48, look.z * 0.92);
                playAction(ActiveAction.PARCOOL_CAT_LEAP, 0.55F);
            } else if (slideDir.lengthSqr() > 1e-4) {
                float t = slideTicks / 13.0F;
                double spd = 0.22 + 0.46 * t;
                player.setDeltaMovement(slideDir.x * spd, player.getDeltaMovement().y, slideDir.z * spd);
            }
            wasOnGround = onGround;
            wasSneakDown = sneakDown;
            wasJumpDown = jumpDown;
            return;
        }

        // Heavy landing recovery slowdown
        if (hardLandSlowTicks > 0) {
            hardLandSlowTicks--;
            player.setSprinting(false);
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x * 0.38, v.y, v.z * 0.38);
        }

        // 1. BREAKFALL ROLL on high-altitude landing (hold Shift when landing from >= 4 blocks)
        if (onGround && !wasOnGround) {
            double fallH = peakAirY > -1e9 ? Math.max(peakAirY - player.getY(), player.fallDistance) : player.fallDistance;
            peakAirY = Double.NEGATIVE_INFINITY;
            skydiving = false;
            wallSliding = false;
            clinging = false;
            wallRunDir = 0;
            wallRunTicks = 0;
            if (isLooping(activeAction)) activeAction = ActiveAction.NONE;

            if (fallH >= 3.0) {
                hardLandSlowTicks = fallH >= 5.5 ? 10 : 7;
                player.setSprinting(false);
                Vec3 v = player.getDeltaMovement();
                player.setDeltaMovement(v.x * 0.30, v.y, v.z * 0.30);
            }
        }

        // 2. GROUND MOVES: Slide & Vault
        if (onGround) {
            skydiving = false;
            wallSliding = false;
            clinging = false;
            wallRunDir = 0;
            wallRunTicks = 0;
            if (isLooping(activeAction)) activeAction = ActiveAction.NONE;

            boolean sprinting = player.isSprinting() || (fwdDown && player.getDeltaMovement().horizontalDistance() > 0.17);
            if (sprinting && sneakPressed && slideCooldown == 0) {
                slideTicks = 13;
                slideCooldown = 22;
                slideDir = flatForward(player);
                player.setDeltaMovement(slideDir.x * 0.72, player.getDeltaMovement().y, slideDir.z * 0.72);
                playAction(ActiveAction.PARCOOL_SLIDE, 0.65F);
            } else if (sprinting && jumpPressed && vaultCooldown == 0 && canVaultAhead(player)) {
                vaultCooldown = 16;
                Vec3 look = flatForward(player);
                player.setDeltaMovement(look.x * 0.65, 0.58, look.z * 0.65);
                playAction(ActiveAction.PARCOOL_VAULT, 0.50F);
            }

            wasOnGround = onGround;
            wasSneakDown = sneakDown;
            wasJumpDown = jumpDown;
            return;
        }

        // 3. AIRBORNE MOVES
        Vec3 vel = player.getDeltaMovement();
        Vec3 fwd = flatForward(player);
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x);

        // 3a. CLING TO CLIFF & CLIMB UP / DIRECTIONAL LEDGE JUMP
        if (clinging) {
            if (sneakPressed || !hasLedgeAhead(player)) {
                clinging = false;
                clingCooldown = 12;
                activeAction = ActiveAction.NONE;
            } else if (jumpPressed) {
                clinging = false;
                clingCooldown = 16;
                if (backDown || leftDown || rightDown) {
                    Vec3 dir = fwd.scale(-0.42);
                    if (backDown) dir = dir.add(fwd.scale(-0.35));
                    if (leftDown) dir = dir.add(right.scale(-0.52));
                    if (rightDown) dir = dir.add(right.scale(0.52));
                    wallJumpCooldown = 12;
                    peakAirY = player.getY();
                    player.resetFallDistance();
                    player.setDeltaMovement(dir.x, 0.60, dir.z);
                    playAction(ActiveAction.PARCOOL_WALL_JUMP, 0.45F);
                } else {
                    player.setDeltaMovement(fwd.x * 0.42, 0.64, fwd.z * 0.42);
                    playAction(ActiveAction.PARCOOL_CLIMB_UP, 0.52F);
                }
            } else {
                player.setDeltaMovement(0.0, 0.0, 0.0);
                player.resetFallDistance();
                if (activeAction != ActiveAction.PARCOOL_CLING) {
                    playAction(ActiveAction.PARCOOL_CLING, 1.0F);
                }
            }
            wasOnGround = onGround;
            wasSneakDown = sneakDown;
            wasJumpDown = jumpDown;
            return;
        } else if (clingCooldown == 0 && fwdDown && vel.y < 0.15 && vel.y > -0.55 && hasLedgeAhead(player)) {
            clinging = true;
            skydiving = false;
            wallSliding = false;
            wallRunDir = 0;
            player.setDeltaMovement(0.0, 0.0, 0.0);
            player.resetFallDistance();
            playAction(ActiveAction.PARCOOL_CLING, 1.0F);
            wasOnGround = onGround;
            wasSneakDown = sneakDown;
            wasJumpDown = jumpDown;
            return;
        }

        // Adjacent solid walls
        boolean wallLeft = isSolidAtOffset(player, right.scale(-0.72), 0.7) && isSolidAtOffset(player, right.scale(-0.72), 1.4);
        boolean wallRight = isSolidAtOffset(player, right.scale(0.72), 0.7) && isSolidAtOffset(player, right.scale(0.72), 1.4);
        boolean wallFront = isSolidAtOffset(player, fwd.scale(0.72), 0.7) && isSolidAtOffset(player, fwd.scale(0.72), 1.4);
        boolean touchingWall = wallLeft || wallRight || wallFront;

        // 3b. DIRECTIONAL WALL JUMP:
        //  - Into front wall (W / neutral) -> boost UP (instead of kicking backward)
        //  - Holding S -> boost UP + BACK
        //  - Holding A / D (away from wall or strafing) -> boost UP + THAT SIDE
        //  - Side wall-run holding W only -> boost UP + FORWARD along the wall
        if (jumpPressed && wallJumpCooldown == 0 && (wallSliding || wallRunDir != 0) && touchingWall) {
            Vec3 kick = Vec3.ZERO;
            double jumpY = 0.66;

            if (backDown) {
                kick = kick.add(fwd.scale(-0.56));
                jumpY = 0.62;
            } else if (fwdDown && !wallFront) {
                kick = kick.add(fwd.scale(0.45));
            } else if (wallFront && fwdDown) {
                kick = kick.add(fwd.scale(0.10));
                jumpY = 0.72;
            }

            if (leftDown && !wallLeft) {
                kick = kick.add(right.scale(-0.62));
                jumpY = 0.64;
            }
            if (rightDown && !wallRight) {
                kick = kick.add(right.scale(0.62));
                jumpY = 0.64;
            }

            // Pure vertical climb-boost if no horizontal direction was added
            if (kick.lengthSqr() < 1e-4) {
                jumpY = 0.72;
            }

            wallJumpCooldown = 12;
            wallRunDir = 0;
            wallRunTicks = 0;
            wallSliding = false;
            skydiving = false;
            peakAirY = player.getY();
            player.resetFallDistance();
            player.setDeltaMovement(kick.x, jumpY, kick.z);
            playAction(ActiveAction.PARCOOL_WALL_JUMP, 0.45F);
            wasOnGround = onGround;
            wasSneakDown = sneakDown;
            wasJumpDown = jumpDown;
            return;
        }

        // 3c. HORIZONTAL WALL RUN (Sprint + Forward alongside a left or right wall)
        if (fwdDown && (wallLeft || wallRight) && vel.y > -0.35 && wallRunTicks < 34) {
            int dir = wallRight ? 1 : -1;
            wallRunDir = dir;
            wallRunTicks++;
            wallSliding = false;
            skydiving = false;
            player.resetFallDistance();
            player.setDeltaMovement(fwd.x * 0.42, Math.max(vel.y, -0.02), fwd.z * 0.42);
            ActiveAction wrAnim = dir > 0 ? ActiveAction.PARCOOL_WALL_RUN_RIGHT : ActiveAction.PARCOOL_WALL_RUN_LEFT;
            if (activeAction != wrAnim) {
                playAction(wrAnim, 1.0F);
            }
            wasOnGround = onGround;
            wasSneakDown = sneakDown;
            wasJumpDown = jumpDown;
            return;
        } else if (wallRunDir != 0) {
            wallRunDir = 0;
            if (activeAction == ActiveAction.PARCOOL_WALL_RUN_LEFT || activeAction == ActiveAction.PARCOOL_WALL_RUN_RIGHT) {
                activeAction = ActiveAction.NONE;
            }
        }

        // 3d. WALL SLIDE (grab wall when airborne & pressed against wall)
        if (touchingWall && vel.y < 0.05 && (sneakDown || (wallFront && fwdDown) || (wallLeft && leftDown) || (wallRight && rightDown))) {
            wallSliding = true;
            skydiving = false;
            player.resetFallDistance();
            player.setDeltaMovement(vel.x * 0.4, Math.max(vel.y, -0.10), vel.z * 0.4);
            if (activeAction != ActiveAction.PARCOOL_WALL_SLIDE) {
                playAction(ActiveAction.PARCOOL_WALL_SLIDE, 1.0F);
            }
            wasOnGround = onGround;
            wasSneakDown = sneakDown;
            wasJumpDown = jumpDown;
            return;
        } else if (wallSliding) {
            wallSliding = false;
            if (activeAction == ActiveAction.PARCOOL_WALL_SLIDE) {
                activeAction = ActiveAction.NONE;
            }
        }

        // 3e. SKYDIVE (falling >= 4 blocks)
        double currentFall = peakAirY > -1e9 ? Math.max(peakAirY - player.getY(), player.fallDistance) : player.fallDistance;
        if (currentFall >= 4.0 && vel.y < -0.35) {
            skydiving = true;
            if (activeAction != ActiveAction.PARCOOL_SKYDIVE && !isDashActive()) {
                playAction(ActiveAction.PARCOOL_SKYDIVE, 1.0F);
            }
        } else if (skydiving) {
            skydiving = false;
            if (activeAction == ActiveAction.PARCOOL_SKYDIVE) {
                activeAction = ActiveAction.NONE;
            }
        }

        wasOnGround = onGround;
        wasSneakDown = sneakDown;
        wasJumpDown = jumpDown;
    }

    private static void triggerDash(Minecraft mc, Player player, boolean fwdDown, boolean backDown, boolean leftDown, boolean rightDown) {
        Vec3 fwd = cameraForward(mc, player);
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
        Vec3 dir = Vec3.ZERO;
        ActiveAction anim = ActiveAction.DASH_FORWARD;

        if (backDown && !fwdDown) {
            dir = fwd.scale(-1.0);
            anim = ActiveAction.DASH_BACK;
        } else if (leftDown && !rightDown) {
            dir = right.scale(-1.0);
            anim = ActiveAction.DASH_LEFT;
        } else if (rightDown && !leftDown) {
            dir = right;
            anim = ActiveAction.DASH_RIGHT;
        } else {
            dir = fwd;
            anim = ActiveAction.DASH_FORWARD;
        }

        if (dir.lengthSqr() < 1e-4) dir = fwd;
        dir = dir.normalize();

        dashDir = dir;
        dashTicks = 10;
        dashCooldown = 16;
        double dashScale = getDashSpeedScale();
        player.setDeltaMovement(dir.x * 0.64 * dashScale, Math.max(player.getDeltaMovement().y, 0.10), dir.z * 0.64 * dashScale);
        playAction(anim, 0.45F);

        // Compute exact movement yaw for Wind Streaks + Vulto Afterimage VFX!
        float dashYaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        SaoDashVfxRenderer.spawnDashWind(player.position(), dashYaw, 0x7FE3FF);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SaoUiSounds.SAO_DASH, 1.05F, 0.72F));
        com.aincrad.engine.skill.SaoEntityState.get(player).iframeTicks = 6;
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                new com.aincrad.ui.SaoUiFabricMod.C2SCombatAction(com.aincrad.ui.SaoUiFabricMod.C2SCombatAction.ACTION_DODGE, 0));
    }

    private static void resetContinuous() {
        crawling = false;
        clinging = false;
        wallSliding = false;
        wallRunDir = 0;
        wallRunTicks = 0;
        slideTicks = 0;
        dashTicks = 0;
        skydiving = false;
        peakAirY = Double.NEGATIVE_INFINITY;
        if (isLooping(activeAction)) activeAction = ActiveAction.NONE;
    }

    private static double getDashSpeedScale() {
        int lv = Math.max(1, com.aincrad.combat.client.ClientStatsCache.level);
        int agi = Math.max(1, com.aincrad.combat.client.ClientStatsCache.agi);
        return Math.min(2.5, Math.max(1.0, 1.0 + (lv - 1) * 0.008 + (agi - 1) * 0.022));
    }

    private static Vec3 cameraForward(Minecraft mc, Player p) {
        float yaw = SaoCameraController.isTpsActive(mc) ? SaoCameraController.getCamYaw() : p.getYRot();
        float rad = (float) Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad)).normalize();
    }

    private static Vec3 flatForward(Player p) {
        float rad = (float) Math.toRadians(p.getYRot());
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad)).normalize();
    }

    private static boolean canVaultAhead(Player p) {
        Vec3 fwd = flatForward(p);
        return isSolidAtOffset(p, fwd.scale(0.85), 0.45)
                && !isSolidAtOffset(p, fwd.scale(0.85), 1.45)
                && !isSolidAtOffset(p, fwd.scale(0.85), 2.25);
    }

    private static boolean hasLedgeAhead(Player p) {
        Vec3 fwd = flatForward(p);
        return isSolidAtOffset(p, fwd.scale(0.75), 1.45)
                && !isSolidAtOffset(p, fwd.scale(0.75), 2.35);
    }

    private static boolean isSolidAtOffset(Player p, Vec3 offset, double dy) {
        Level lvl = p.level();
        BlockPos pos = BlockPos.containing(p.getX() + offset.x, p.getY() + dy, p.getZ() + offset.z);
        return lvl.getBlockState(pos).isSolid();
    }
}
