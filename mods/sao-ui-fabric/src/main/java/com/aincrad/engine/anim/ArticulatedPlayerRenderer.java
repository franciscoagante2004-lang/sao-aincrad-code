package com.aincrad.engine.anim;

import com.aincrad.engine.combat.SaoWeaponCapabilities;
import com.aincrad.engine.combat.WeaponCapability;
import com.aincrad.engine.skill.SaoEntityState;
import com.aincrad.ui.client.anim.SaoMovementController;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Epic-Fight-faithful 20-joint Linear Blend Skinning (LBS) Player Renderer:
 * - Loads `biped.json` (260 vertices, max 3 joint influences, 41 weights, 12 mesh parts, 20 joints).
 * - Uses Epic Fight LinkAnimation-style Quaternion SLERP + Translation LERP transitions between
 *   any two animations (Idle <-> Attack1 <-> Attack2 <-> Attack3 <-> Dash <-> Parkour <-> Guard).
 * - Uses sub-tick partialTick interpolation so 20Hz combat/locomotion ticks render smoothly at 60/120+ FPS.
 * - Attaches our 14 custom 3D .obj SAO weapons directly to `Tool_R` and `Tool_L` world matrices.
 */
public final class ArticulatedPlayerRenderer {
    private ArticulatedPlayerRenderer() {}

    /**
     * Epic Fight Layer + LinkAnimation equivalent per player:
     * Captures the exact current 20-joint Pose when an animation clip changes and smoothly
     * interpolates (Quaternion SLERP + Vector3f LERP) over `linkDuration` seconds.
     */
    private static final class PlayerAnimState {
        String lastClipKey = null;
        Map<String, SaoEngineClip.JointTransform> linkStartPose = null;
        Map<String, SaoEngineClip.JointTransform> lastRenderedPose = null;
        float linkElapsed = 0.0F;
        float linkDuration = 0.14F;
        long lastNanos = System.nanoTime();

        Map<String, SaoEngineClip.JointTransform> updateAndBlend(
                String clipKey,
                Map<String, SaoEngineClip.JointTransform> targetPose,
                float transitionSec
        ) {
            long now = System.nanoTime();
            float dt = Mth.clamp((now - lastNanos) / 1_000_000_000.0F, 0.0001F, 0.05F);
            lastNanos = now;

            if (lastClipKey == null) {
                lastClipKey = clipKey;
                lastRenderedPose = targetPose;
                return targetPose;
            }

            if (!lastClipKey.equals(clipKey)) {
                lastClipKey = clipKey;
                linkStartPose = lastRenderedPose;
                linkElapsed = 0.0F;
                linkDuration = Math.max(0.05F, transitionSec);
            }

            Map<String, SaoEngineClip.JointTransform> out;
            if (linkStartPose != null && linkElapsed < linkDuration) {
                linkElapsed += dt;
                float t = Mth.clamp(linkElapsed / linkDuration, 0.0F, 1.0F);
                // Smoothstep ease matching LinkAnimation's fluid curve
                float alpha = t * t * (3.0F - 2.0F * t);
                out = SaoEngineClip.blendPose(linkStartPose, targetPose, alpha);
                if (t >= 1.0F) {
                    linkStartPose = null;
                }
            } else {
                // Micro-filter only for subtle jitter smoothing without adding latency to fast swings
                float microAlpha = 1.0F - (float) Math.exp(-42.0F * dt);
                out = (lastRenderedPose != null)
                        ? SaoEngineClip.blendPose(lastRenderedPose, targetPose, microAlpha)
                        : targetPose;
            }

            lastRenderedPose = out;
            return out;
        }
    }

    private static final Map<UUID, PlayerAnimState> ANIM_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, Matrix4f[]> LAST_SKIN_MATS = new ConcurrentHashMap<>();

    public static Matrix4f getJointSkinMatrix(Player player, String jointName) {
        if (player == null || jointName == null) return null;
        Matrix4f[] mats = LAST_SKIN_MATS.get(player.getUUID());
        Integer idx = SaoEngineClip.JOINT_INDEX.get(jointName);
        if (mats == null || idx == null || idx < 0 || idx >= mats.length) return null;
        return mats[idx];
    }
    private static final Map<UUID, net.minecraft.world.phys.Vec3> HEAD_OFFSETS = new ConcurrentHashMap<>();

    public static net.minecraft.world.phys.Vec3 getHeadCrystalOffset(net.minecraft.world.entity.player.Player player) {
        net.minecraft.world.phys.Vec3 v = HEAD_OFFSETS.get(player.getUUID());
        return v != null ? v : new net.minecraft.world.phys.Vec3(0.0, player.getBbHeight() + 0.16, 0.0);
    }

    private static final class MeshPart {
        final String name;
        final int[] posIdx;
        final int[] uvIdx;
        final int[] normIdx;
        final int vertCount;

        MeshPart(String name, int[] posIdx, int[] uvIdx, int[] normIdx, int vertCount) {
            this.name = name;
            this.posIdx = posIdx;
            this.uvIdx = uvIdx;
            this.normIdx = normIdx;
            this.vertCount = vertCount;
        }
    }

    private static final class BipedSkinnedMesh {
        final int vertexCount;
        final float[] posX, posY, posZ;
        final float[] u, v;
        final float[] normX, normY, normZ;
        final int[] infCount;
        final int[][] infJoint;
        final float[][] infWeight;
        final List<MeshPart> parts;

        // Reusable scratch buffers for zero-allocation skinning per frame
        final float[] outX, outY, outZ;
        final Matrix4f[] worldMats = new Matrix4f[SaoEngineClip.JOINT_COUNT];
        final Matrix4f[] skinMats = new Matrix4f[SaoEngineClip.JOINT_COUNT];

        BipedSkinnedMesh(
                int vertexCount,
                float[] posX, float[] posY, float[] posZ,
                float[] u, float[] v,
                float[] normX, float[] normY, float[] normZ,
                int[] infCount, int[][] infJoint, float[][] infWeight,
                List<MeshPart> parts
        ) {
            this.vertexCount = vertexCount;
            this.posX = posX;
            this.posY = posY;
            this.posZ = posZ;
            this.u = u;
            this.v = v;
            this.normX = normX;
            this.normY = normY;
            this.normZ = normZ;
            this.infCount = infCount;
            this.infJoint = infJoint;
            this.infWeight = infWeight;
            this.parts = parts;
            this.outX = new float[vertexCount];
            this.outY = new float[vertexCount];
            this.outZ = new float[vertexCount];
            for (int i = 0; i < SaoEngineClip.JOINT_COUNT; i++) {
                worldMats[i] = new Matrix4f();
                skinMats[i] = new Matrix4f();
            }
        }

        void skinAndDraw(PoseStack poseStack, VertexConsumer vc, int packedLight, int overlay, boolean armsOnly) {
            // 1. Linear Blend Skinning (LBS) for all 260 vertices across up to 3 joints
            for (int vi = 0; vi < vertexCount; vi++) {
                float sx = posX[vi], sy = posY[vi], sz = posZ[vi];
                int cnt = infCount[vi];
                if (cnt <= 0) {
                    outX[vi] = sx;
                    outY[vi] = sy;
                    outZ[vi] = sz;
                    continue;
                }
                float ax = 0.0F, ay = 0.0F, az = 0.0F;
                for (int k = 0; k < cnt; k++) {
                    Matrix4f m = skinMats[infJoint[vi][k]];
                    float w = infWeight[vi][k];
                    ax += w * (m.m00() * sx + m.m10() * sy + m.m20() * sz + m.m30());
                    ay += w * (m.m01() * sx + m.m11() * sy + m.m21() * sz + m.m31());
                    az += w * (m.m02() * sx + m.m12() * sy + m.m22() * sz + m.m32());
                }
                outX[vi] = ax;
                outY[vi] = ay;
                outZ[vi] = az;
            }

            // 2. Emit triangles as degenerate quads (v0, v1, v2, v2) for MC QUADS RenderType
            PoseStack.Pose pose = poseStack.last();
            Matrix4f mat = pose.pose();
            Vector3f tmpNorm = new Vector3f();

            for (MeshPart part : parts) {
                if (armsOnly && !part.name.equals("rightArm") && !part.name.equals("rightSleeve")
                        && !part.name.equals("leftArm") && !part.name.equals("leftSleeve")) {
                    continue;
                }
                for (int i = 0; i + 2 < part.vertCount; i += 3) {
                    int p0 = part.posIdx[i], p1 = part.posIdx[i + 1], p2 = part.posIdx[i + 2];
                    int u0 = part.uvIdx[i], u1 = part.uvIdx[i + 1], u2 = part.uvIdx[i + 2];
                    int n0 = part.normIdx[i], n1 = part.normIdx[i + 1], n2 = part.normIdx[i + 2];

                    emitSkinnedVertex(vc, pose, mat, p0, u0, n0, packedLight, overlay, tmpNorm);
                    emitSkinnedVertex(vc, pose, mat, p1, u1, n1, packedLight, overlay, tmpNorm);
                    emitSkinnedVertex(vc, pose, mat, p2, u2, n2, packedLight, overlay, tmpNorm);
                    emitSkinnedVertex(vc, pose, mat, p2, u2, n2, packedLight, overlay, tmpNorm);
                }
            }
        }

        private void emitSkinnedVertex(VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
                                       int pi, int ui, int ni, int packedLight, int overlay, Vector3f tmpNorm) {
            float nx = normX[ni], ny = normY[ni], nz = normZ[ni];
            int cnt = infCount[pi];
            if (cnt > 0) {
                Matrix4f m = skinMats[infJoint[pi][0]];
                tmpNorm.set(
                        m.m00() * nx + m.m10() * ny + m.m20() * nz,
                        m.m01() * nx + m.m11() * ny + m.m21() * nz,
                        m.m02() * nx + m.m12() * ny + m.m22() * nz
                );
                if (tmpNorm.lengthSquared() > 1e-6F) tmpNorm.normalize();
            } else {
                tmpNorm.set(nx, ny, nz);
            }

            vc.addVertex(mat, outX[pi], outY[pi], outZ[pi])
                    .setColor(255, 255, 255, 255)
                    .setUv(u[ui], v[ui])
                    .setOverlay(overlay)
                    .setLight(packedLight)
                    .setNormal(pose, tmpNorm.x, tmpNorm.y, tmpNorm.z);
        }
    }

    private static BipedSkinnedMesh bipedMesh;
    private static boolean meshLoadAttempted = false;

    private static synchronized BipedSkinnedMesh getBipedMesh() {
        if (bipedMesh != null || meshLoadAttempted) return bipedMesh;
        meshLoadAttempted = true;
        SaoEngineClip.ensureBindLoaded();
        try (InputStream is = ArticulatedPlayerRenderer.class.getResourceAsStream("/assets/saoui/animmodels/biped.json")) {
            if (is == null) return null;
            JsonObject root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject verts = root.getAsJsonObject("vertices");

            float[] posArr = readFloatArray(verts.getAsJsonObject("positions").getAsJsonArray("array"));
            float[] uvArr = readFloatArray(verts.getAsJsonObject("uvs").getAsJsonArray("array"));
            float[] normArr = readFloatArray(verts.getAsJsonObject("normals").getAsJsonArray("array"));
            float[] weightArr = readFloatArray(verts.getAsJsonObject("weights").getAsJsonArray("array"));
            int[] vcounts = readIntArray(verts.getAsJsonObject("vcounts").getAsJsonArray("array"));
            int[] vindices = readIntArray(verts.getAsJsonObject("vindices").getAsJsonArray("array"));

            int vCount = vcounts.length;
            float[] posX = new float[vCount], posY = new float[vCount], posZ = new float[vCount];
            for (int i = 0; i < vCount; i++) {
                posX[i] = posArr[i * 3];
                posY[i] = posArr[i * 3 + 1];
                posZ[i] = posArr[i * 3 + 2];
            }

            int uvCount = uvArr.length / 2;
            float[] u = new float[uvCount], v = new float[uvCount];
            for (int i = 0; i < uvCount; i++) {
                u[i] = uvArr[i * 2];
                v[i] = uvArr[i * 2 + 1];
            }

            int nCount = normArr.length / 3;
            float[] normX = new float[nCount], normY = new float[nCount], normZ = new float[nCount];
            for (int i = 0; i < nCount; i++) {
                normX[i] = normArr[i * 3];
                normY[i] = normArr[i * 3 + 1];
                normZ[i] = normArr[i * 3 + 2];
            }

            int[][] infJoint = new int[vCount][];
            float[][] infWeight = new float[vCount][];
            int cursor = 0;
            for (int i = 0; i < vCount; i++) {
                int c = vcounts[i];
                infJoint[i] = new int[c];
                infWeight[i] = new float[c];
                for (int k = 0; k < c; k++) {
                    infJoint[i][k] = Mth.clamp(vindices[cursor++], 0, SaoEngineClip.JOINT_COUNT - 1);
                    infWeight[i][k] = weightArr[vindices[cursor++]];
                }
            }

            List<MeshPart> parts = new ArrayList<>();
            JsonObject partsObj = verts.getAsJsonObject("parts");
            for (Map.Entry<String, JsonElement> e : partsObj.entrySet()) {
                JsonObject po = e.getValue().getAsJsonObject();
                int count = po.get("count").getAsInt();
                int[] arr = readIntArray(po.getAsJsonArray("array"));
                int[] pi = new int[count], ui = new int[count], ni = new int[count];
                for (int i = 0; i < count; i++) {
                    pi[i] = arr[i * 3];
                    ui[i] = arr[i * 3 + 1];
                    ni[i] = arr[i * 3 + 2];
                }
                parts.add(new MeshPart(e.getKey(), pi, ui, ni, count));
            }

            bipedMesh = new BipedSkinnedMesh(
                    vCount, posX, posY, posZ, u, v, normX, normY, normZ,
                    vcounts, infJoint, infWeight, parts
            );
            return bipedMesh;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private static float[] readFloatArray(JsonArray arr) {
        float[] out = new float[arr.size()];
        for (int i = 0; i < out.length; i++) out[i] = arr.get(i).getAsFloat();
        return out;
    }

    private static int[] readIntArray(JsonArray arr) {
        int[] out = new int[arr.size()];
        for (int i = 0; i < out.length; i++) out[i] = arr.get(i).getAsInt();
        return out;
    }

    public static boolean tryRender(PlayerRenderState state, PoseStack poseStack,
                                    MultiBufferSource buffer, int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        if (!(mc.level.getEntity(state.id) instanceof AbstractClientPlayer player)) return false;
        if (player.isInvisible() || player.isSpectator()) {
            return false;
        }

        BipedSkinnedMesh mesh = getBipedMesh();
        if (mesh == null) return false;

        ItemStack mainItem = player.getMainHandItem();
        WeaponCapability cap = SaoWeaponCapabilities.get(player);

        float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float limbSwingAmount = player.walkAnimation.speed(partialTick);
        float ageInTicks = player.tickCount + partialTick;

        float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, player.yHeadRotO, player.yHeadRot);
        float netHeadYawRad = (float) Math.toRadians(Mth.wrapDegrees(headYaw - bodyYaw));
        float headPitchRad = (float) Math.toRadians(Mth.lerp(partialTick, player.xRotO, player.getXRot()));

        SaoEntityState engState = SaoEntityState.get(player);
        SaoMovementController.ActiveAction moveAction = SaoMovementController.getActiveAction();

        Map<String, SaoEngineClip.JointTransform> targetPose = null;
        String clipKey = "idle";
        float transitionSec = 0.15F;

        // 1. Full-body Action / Reaction Layer (HIGHEST priority)
        if (player.isDeadOrDying()) {
            SaoEngineClip dClip = SaoEngineClip.get("ef/living/death");
            if (dClip != null) {
                float p = Math.min(1.0F, (player.deathTime + partialTick) / 20.0F);
                targetPose = dClip.sampleLocalPose(p, 0.0F, 0.0F, 0.0F);
                clipKey = "death";
                transitionSec = 0.12F;
            }
        } else if (engState.chargingSkill && engState.chargingClip != null) {
            float p = Math.min(1.0F, (engState.chargeTicks + partialTick) / 14.0F);
            targetPose = engState.chargingClip.sampleLocalPose(p, netHeadYawRad, headPitchRad, 0.25F);
            clipKey = "charge:" + engState.chargingClip.name;
            transitionSec = 0.08F;
        } else if (engState.activeClip != null) {
            float p = engState.getInterpolatedProgress01(partialTick);
            targetPose = engState.activeClip.sampleLocalPose(p, netHeadYawRad, headPitchRad, 0.30F);
            clipKey = "combat:" + engState.getActiveAnimKey();
            transitionSec = 0.10F;
        } else if (engState.reactionClip != null) {
            float p = engState.getReactionProgress01(partialTick);
            targetPose = engState.reactionClip.sampleLocalPose(p, netHeadYawRad, headPitchRad, 0.20F);
            clipKey = "react:" + engState.reactionClip.name;
            transitionSec = 0.08F;
        } else if (moveAction != SaoMovementController.ActiveAction.NONE) {
            String efMove = mapEfMovementClip(moveAction);
            if (efMove != null) {
                SaoEngineClip moveEfClip = SaoEngineClip.get(efMove);
                if (moveEfClip != null) {
                    float p = SaoMovementController.isLooping(moveAction)
                            ? (((ageInTicks / 20.0F) % moveEfClip.maxTimeSec) / moveEfClip.maxTimeSec)
                            : SaoMovementController.getActionProgress();
                    targetPose = moveEfClip.sampleLocalPose(p, netHeadYawRad, headPitchRad, 0.35F);
                    clipKey = "move_ef:" + efMove;
                    transitionSec = 0.08F;
                }
            }
            if (targetPose == null) {
                String clipName = mapMovementClip(moveAction);
                SaoAnimClip moveClip = SaoAnimClip.get(clipName);
                if (moveClip != null) {
                    float p = SaoMovementController.isLooping(moveAction)
                            ? ((ageInTicks / 20.0F) % (moveClip.durationFrames / moveClip.fps)) / (moveClip.durationFrames / moveClip.fps)
                            : SaoMovementController.getActionProgress();
                    targetPose = SaoEngineClip.fromMcEulers(moveClip.sampleLocalEulers(p, netHeadYawRad, headPitchRad, 0.45F));
                    clipKey = "move:" + clipName;
                    transitionSec = 0.12F;
                }
            }
        } else {
            // 2. Base Layer (All Epic Fight LivingMotions)
            if (player.isSleeping()) {
                targetPose = sampleEfLoop("ef/living/sleep", ageInTicks, 1.0F, netHeadYawRad, headPitchRad, 0.1F);
                clipKey = "living:sleep";
            } else if (player.isPassenger()) {
                targetPose = sampleEfLoop("ef/living/mount", ageInTicks, 1.0F, netHeadYawRad, headPitchRad, 0.75F);
                clipKey = "living:mount";
            } else if (player.onClimbable()) {
                targetPose = sampleEfLoop("ef/living/climb", ageInTicks, 1.2F, netHeadYawRad, headPitchRad, 0.50F);
                clipKey = "living:climb";
            } else if (player.isFallFlying()) {
                targetPose = sampleEfLoop("ef/living/fly", ageInTicks, 1.0F, netHeadYawRad, headPitchRad, 0.35F);
                clipKey = "living:elytra";
            } else if (player.isSwimming()) {
                targetPose = sampleEfLoop("ef/living/swim", ageInTicks, 1.15F, netHeadYawRad, headPitchRad, 0.45F);
                clipKey = "living:swim";
            } else if (player.isInWater() && !player.onGround()) {
                targetPose = sampleEfLoop("ef/living/float", ageInTicks, 1.0F, netHeadYawRad, headPitchRad, 0.65F);
                clipKey = "living:float";
            } else if (player.getAbilities().flying) {
                String fClip = limbSwingAmount > 0.08F ? "ef/living/creative_fly_forward" : "ef/living/creative_idle";
                targetPose = sampleEfLoop(fClip, ageInTicks, 1.0F, netHeadYawRad, headPitchRad, 0.70F);
                clipKey = "living:" + fClip;
            } else if (!player.onGround()) {
                String airEf = player.getDeltaMovement().y > 0.05 ? "ef/living/jump" : "ef/living/fall";
                targetPose = sampleEfLoop(airEf, ageInTicks, 1.0F, netHeadYawRad, headPitchRad, 0.70F);
                clipKey = "air:" + airEf;
                transitionSec = 0.14F;
            } else if (player.isCrouching()) {
                String cEf = limbSwingAmount > 0.08F ? "ef/living/sneak" : "ef/living/kneel";
                targetPose = sampleEfLoop(cEf, ageInTicks, 1.0F, netHeadYawRad, headPitchRad, 0.75F);
                clipKey = "crouch:" + cEf;
                transitionSec = 0.15F;
            } else if (cap != null) {
                boolean sprinting = player.isSprinting() && limbSwingAmount > 0.10F;
                String animPath = engState.guarding
                        ? (limbSwingAmount > 0.04F ? cap.walkAnim : cap.idleAnim)
                        : (sprinting ? cap.runAnim
                        : (limbSwingAmount > 0.08F ? cap.walkAnim : cap.idleAnim));
                float spd = engState.guarding ? 0.45F : (sprinting ? 1.15F * getSprintAnimScale(player) : 1.0F);
                targetPose = sampleEfLoop(animPath, ageInTicks, spd, netHeadYawRad, headPitchRad, 0.75F);
                clipKey = "loco:" + animPath + (engState.guarding ? ":guard" : "");
                transitionSec = 0.16F;
            } else {
                boolean sprinting = player.isSprinting() && limbSwingAmount > 0.10F;
                String uEf = engState.guarding
                        ? (limbSwingAmount > 0.04F ? "ef/living/walk" : "ef/living/idle")
                        : (sprinting ? "ef/living/run"
                        : (limbSwingAmount > 0.08F ? "ef/living/walk" : "ef/living/idle"));
                float spd = engState.guarding ? 0.45F : (sprinting ? 1.15F * getSprintAnimScale(player) : 1.0F);
                targetPose = sampleEfLoop(uEf, ageInTicks, spd, netHeadYawRad, headPitchRad, 0.80F);
                clipKey = "unarmed:" + uEf + (engState.guarding ? ":guard" : "");
                transitionSec = 0.16F;
            }

            // 3. Composite Layer (Upper-body JointMask for Guard, Eat, Drink, Dig over Base Layer legs)
            if (targetPose != null && !targetPose.isEmpty()) {
                if (engState.guarding && cap != null) {
                    SaoEngineClip blk = SaoEngineClip.get(cap.blockAnim);
                    if (blk != null) {
                        Map<String, SaoEngineClip.JointTransform> upper = blk.sampleLocalPose(0.5F, netHeadYawRad, headPitchRad, 0.65F);
                        targetPose = composeUpperBody(targetPose, upper);
                        clipKey = clipKey + "+guard:" + cap.blockAnim;
                        transitionSec = 0.12F;
                    }
                } else if (player.isUsingItem()) {
                    var useAnim = player.getUseItem().getUseAnimation();
                    String usePath = (useAnim == net.minecraft.world.item.ItemUseAnimation.DRINK) ? "ef/living/drink_mainhand"
                            : (useAnim == net.minecraft.world.item.ItemUseAnimation.EAT ? "ef/living/eat_mainhand" : null);
                    if (usePath != null) {
                        Map<String, SaoEngineClip.JointTransform> upper = sampleEfLoop(usePath, ageInTicks, 1.0F, netHeadYawRad, headPitchRad, 0.55F);
                        if (upper != null) {
                            targetPose = composeUpperBody(targetPose, upper);
                            clipKey = clipKey + "+" + usePath;
                            transitionSec = 0.14F;
                        }
                    }
                } else if (player.swinging && cap == null) {
                    Map<String, SaoEngineClip.JointTransform> upper = sampleEfLoop("ef/living/dig_mainhand", ageInTicks, 1.4F, netHeadYawRad, headPitchRad, 0.55F);
                    if (upper != null) {
                        targetPose = composeUpperBody(targetPose, upper);
                        clipKey = clipKey + "+dig";
                        transitionSec = 0.10F;
                    }
                }
            }
        }

        if (targetPose == null || targetPose.isEmpty()) return false;

        Map<String, SaoEngineClip.JointTransform> blendedPose = ANIM_STATES
                .computeIfAbsent(player.getUUID(), id -> new PlayerAnimState())
                .updateAndBlend(clipKey, targetPose, transitionSec);

        SaoEngineClip.computeArmatureMatrices(blendedPose, mesh.worldMats, mesh.skinMats);
        Matrix4f[] cachedSkins = LAST_SKIN_MATS.computeIfAbsent(player.getUUID(), id -> {
            Matrix4f[] arr = new Matrix4f[SaoEngineClip.JOINT_COUNT];
            for (int i = 0; i < arr.length; i++) arr[i] = new Matrix4f();
            return arr;
        });
        for (int i = 0; i < SaoEngineClip.JOINT_COUNT; i++) {
            cachedSkins[i].set(mesh.skinMats[i]);
        }

        Integer headIdx = SaoEngineClip.JOINT_INDEX.get("Head");
        if (headIdx != null) {
            org.joml.Vector3f hp = new org.joml.Vector3f(0.0F, 0.0F, 0.0F);
            mesh.worldMats[headIdx].transformPosition(hp);
            float rad = (float) Math.toRadians(180.0F - bodyYaw);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            float scale = 0.9375F;
            double mx = hp.x * scale;
            double my = hp.z * scale + 0.68;
            double mz = -hp.y * scale;
            HEAD_OFFSETS.put(player.getUUID(), new net.minecraft.world.phys.Vec3(mx * cos + mz * sin, my, -mx * sin + mz * cos));
        }

        poseStack.pushPose();
        // Transform from Epic Fight Z-up (+X right, +Y forward, +Z up) to MC world-aligned player space
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));

        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F),
                OverlayTexture.v(player.hurtTime > 0 || player.deathTime > 0));
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
        mesh.skinAndDraw(poseStack, vc, packedLight, overlay, false);

        boolean skillGlow = engState.chargingSkill || (engState.activeClip != null && engState.activePhase != null && engState.activePhase.cooldownTicks > 0);
        Integer toolRIdx = SaoEngineClip.JOINT_INDEX.get("Tool_R");
        if (toolRIdx != null && !mainItem.isEmpty()) {
            renderHeldItemOnJoint(player, mainItem, HumanoidArm.RIGHT, mesh.worldMats[toolRIdx], poseStack, buffer, packedLight, skillGlow);
            if (skillGlow) {
                BladeRibbonTrailManager.recordFromJointMatrix(
                        player.getUUID(), "R", mesh.worldMats[toolRIdx], Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot), player.getPosition(partialTick), mainItem);
            }
        }
        ItemStack offItem = player.getOffhandItem();
        Integer toolLIdx = SaoEngineClip.JOINT_INDEX.get("Tool_L");
        if (toolLIdx != null && !offItem.isEmpty()) {
            renderHeldItemOnJoint(player, offItem, HumanoidArm.LEFT, mesh.worldMats[toolLIdx], poseStack, buffer, packedLight, skillGlow);
            if (skillGlow) {
                BladeRibbonTrailManager.recordFromJointMatrix(
                        player.getUUID(), "L", mesh.worldMats[toolLIdx], Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot), player.getPosition(partialTick), offItem);
            }
        }

        // Render sheathed weapons on Chest (back) when stowed with Z
        var sheathed = com.aincrad.ui.combat.SaoSheathManager.getClientSheathed(player.getUUID());
        Integer chestIdx = SaoEngineClip.JOINT_INDEX.get("Chest");
        if (sheathed != null && !sheathed.isEmpty() && chestIdx != null) {
            if (!sheathed.main().isEmpty()) {
                poseStack.pushPose();
                poseStack.mulPose(mesh.worldMats[chestIdx]);
                poseStack.translate(-0.14F, -0.18F, 0.10F);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(38.0F));
                Minecraft.getInstance().getItemRenderer().renderStatic(
                        sheathed.main(), net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        packedLight, OverlayTexture.NO_OVERLAY, poseStack, buffer, player.level(), player.getId());
                poseStack.popPose();
            }
            if (!sheathed.off().isEmpty()) {
                poseStack.pushPose();
                poseStack.mulPose(mesh.worldMats[chestIdx]);
                poseStack.translate(0.14F, -0.18F, 0.10F);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-38.0F));
                Minecraft.getInstance().getItemRenderer().renderStatic(
                        sheathed.off(), net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                        packedLight, OverlayTexture.NO_OVERLAY, poseStack, buffer, player.level(), player.getId());
                poseStack.popPose();
            }
        }

        poseStack.popPose();
        return true;
    }

    public static boolean tryRenderFirstPerson(net.minecraft.client.player.LocalPlayer player, float partialTick,
                                               PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        SaoEntityState engState = SaoEntityState.get(player);
        SaoMovementController.ActiveAction moveAction = SaoMovementController.getActiveAction();
        if (!engState.chargingSkill && engState.activeClip == null && !engState.guarding && engState.reactionClip == null
                && moveAction == SaoMovementController.ActiveAction.NONE) {
            return false;
        }
        BipedSkinnedMesh mesh = getBipedMesh();
        if (mesh == null) return false;

        ItemStack mainItem = player.getMainHandItem();
        WeaponCapability cap = SaoWeaponCapabilities.get(player);
        float ageInTicks = player.tickCount + partialTick;

        Map<String, SaoEngineClip.JointTransform> targetPose = null;
        String clipKey = "fp_idle";
        float transitionSec = 0.10F;

        if (engState.chargingSkill && engState.chargingClip != null) {
            float p = Math.min(1.0F, (engState.chargeTicks + partialTick) / 14.0F);
            targetPose = engState.chargingClip.sampleLocalPose(p, 0.0F, 0.0F, 0.0F);
            clipKey = "charge:" + engState.chargingClip.name;
        } else if (engState.activeClip != null) {
            targetPose = engState.activeClip.sampleLocalPose(engState.getInterpolatedProgress01(partialTick), 0.0F, 0.0F, 0.0F);
            clipKey = "combat:" + engState.getActiveAnimKey();
        } else if (engState.reactionClip != null) {
            targetPose = engState.reactionClip.sampleLocalPose(engState.getReactionProgress01(partialTick), 0.0F, 0.0F, 0.0F);
            clipKey = "react:" + engState.reactionClip.name;
        } else if (moveAction != SaoMovementController.ActiveAction.NONE) {
            String efMove = mapEfMovementClip(moveAction);
            if (efMove != null) {
                SaoEngineClip moveEfClip = SaoEngineClip.get(efMove);
                if (moveEfClip != null) {
                    float p = SaoMovementController.isLooping(moveAction)
                            ? (((ageInTicks / 20.0F) % moveEfClip.maxTimeSec) / moveEfClip.maxTimeSec)
                            : SaoMovementController.getActionProgress();
                    targetPose = moveEfClip.sampleLocalPose(p, 0.0F, 0.0F, 0.0F);
                    clipKey = "move_ef:" + efMove;
                }
            }
            if (targetPose == null) {
                String clipName = mapMovementClip(moveAction);
                SaoAnimClip moveClip = SaoAnimClip.get(clipName);
                if (moveClip != null) {
                    float p = SaoMovementController.isLooping(moveAction)
                            ? ((ageInTicks / 20.0F) % (moveClip.durationFrames / moveClip.fps)) / (moveClip.durationFrames / moveClip.fps)
                            : SaoMovementController.getActionProgress();
                    targetPose = SaoEngineClip.fromMcEulers(moveClip.sampleLocalEulers(p, 0.0F, 0.0F, 0.0F));
                    clipKey = "move:" + clipName;
                }
            }
        } else if (engState.guarding && cap != null) {
            SaoEngineClip blk = SaoEngineClip.get(cap.blockAnim);
            if (blk != null) {
                targetPose = blk.sampleLocalPose(0.5F, 0.0F, 0.0F, 0.0F);
                clipKey = "guard_idle:" + cap.blockAnim;
            }
        }
        if (targetPose == null || targetPose.isEmpty()) return false;

        Map<String, SaoEngineClip.JointTransform> blendedPose = ANIM_STATES
                .computeIfAbsent(player.getUUID(), id -> new PlayerAnimState())
                .updateAndBlend(clipKey, targetPose, transitionSec);
        SaoEngineClip.computeArmatureMatrices(blendedPose, mesh.worldMats, mesh.skinMats);
        Matrix4f[] cachedSkins = LAST_SKIN_MATS.computeIfAbsent(player.getUUID(), id -> {
            Matrix4f[] arr = new Matrix4f[SaoEngineClip.JOINT_COUNT];
            for (int i = 0; i < arr.length; i++) arr[i] = new Matrix4f();
            return arr;
        });
        for (int i = 0; i < SaoEngineClip.JOINT_COUNT; i++) {
            cachedSkins[i].set(mesh.skinMats[i]);
        }

        poseStack.pushPose();
        poseStack.translate(0.0F, -1.52F, 0.14F);
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));

        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F),
                OverlayTexture.v(player.hurtTime > 0 || player.deathTime > 0));
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
        mesh.skinAndDraw(poseStack, vc, packedLight, overlay, true);

        boolean skillGlow = engState.chargingSkill || (engState.activeClip != null && engState.activePhase != null && engState.activePhase.cooldownTicks > 0);
        Integer toolRIdx = SaoEngineClip.JOINT_INDEX.get("Tool_R");
        if (toolRIdx != null && !mainItem.isEmpty()) {
            renderHeldItemOnJoint(player, mainItem, HumanoidArm.RIGHT, mesh.worldMats[toolRIdx], poseStack, buffer, packedLight, skillGlow);
            if (skillGlow) {
                BladeRibbonTrailManager.recordFromJointMatrix(
                        player.getUUID(), "R", mesh.worldMats[toolRIdx], Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot), player.getPosition(partialTick), mainItem);
            }
        }
        ItemStack offItem = player.getOffhandItem();
        Integer toolLIdx = SaoEngineClip.JOINT_INDEX.get("Tool_L");
        if (toolLIdx != null && !offItem.isEmpty()) {
            renderHeldItemOnJoint(player, offItem, HumanoidArm.LEFT, mesh.worldMats[toolLIdx], poseStack, buffer, packedLight, skillGlow);
            if (skillGlow) {
                BladeRibbonTrailManager.recordFromJointMatrix(
                        player.getUUID(), "L", mesh.worldMats[toolLIdx], Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot), player.getPosition(partialTick), offItem);
            }
        }

        // Render sheathed weapons on Chest (back) when stowed with Z
        var sheathed = com.aincrad.ui.combat.SaoSheathManager.getClientSheathed(player.getUUID());
        Integer chestIdx = SaoEngineClip.JOINT_INDEX.get("Chest");
        if (sheathed != null && !sheathed.isEmpty() && chestIdx != null) {
            if (!sheathed.main().isEmpty()) {
                poseStack.pushPose();
                poseStack.mulPose(mesh.worldMats[chestIdx]);
                poseStack.translate(-0.14F, -0.18F, 0.10F);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(38.0F));
                Minecraft.getInstance().getItemRenderer().renderStatic(
                        sheathed.main(), net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                        packedLight, OverlayTexture.NO_OVERLAY, poseStack, buffer, player.level(), player.getId());
                poseStack.popPose();
            }
            if (!sheathed.off().isEmpty()) {
                poseStack.pushPose();
                poseStack.mulPose(mesh.worldMats[chestIdx]);
                poseStack.translate(0.14F, -0.18F, 0.10F);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-38.0F));
                Minecraft.getInstance().getItemRenderer().renderStatic(
                        sheathed.off(), net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
                        packedLight, OverlayTexture.NO_OVERLAY, poseStack, buffer, player.level(), player.getId());
                poseStack.popPose();
            }
        }
        poseStack.popPose();
        return true;
    }

    private static float getSprintAnimScale(AbstractClientPlayer player) {
        double val = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        return Mth.clamp((float) (val / 0.13), 1.0F, 2.50F);
    }

    private static Map<String, SaoEngineClip.JointTransform> sampleEfLoop(
            String animPath, float ageInTicks, float speedMult,
            float netHeadYawRad, float headPitchRad, float headTrackWeight) {
        SaoEngineClip clip = SaoEngineClip.get(animPath);
        if (clip == null) return null;
        float sec = (ageInTicks / 20.0F) * speedMult;
        float p = (sec % clip.maxTimeSec) / clip.maxTimeSec;
        return clip.sampleLocalPose(p, netHeadYawRad, headPitchRad, headTrackWeight);
    }

    private static Map<String, SaoEngineClip.JointTransform> composeUpperBody(
            Map<String, SaoEngineClip.JointTransform> basePose,
            Map<String, SaoEngineClip.JointTransform> upperPose) {
        if (upperPose == null || upperPose.isEmpty()) return basePose;
        Map<String, SaoEngineClip.JointTransform> out = new java.util.HashMap<>(upperPose);
        for (String legJoint : new String[]{"Root", "Thigh_R", "Leg_R", "Knee_R", "Thigh_L", "Leg_L", "Knee_L"}) {
            SaoEngineClip.JointTransform jt = basePose.get(legJoint);
            if (jt != null) out.put(legJoint, jt);
        }
        return out;
    }

    private static String mapEfMovementClip(SaoMovementController.ActiveAction action) {
        return switch (action) {
            case DASH_FORWARD -> "dodge/step_f";
            case DASH_BACK -> "dodge/step_b";
            case DASH_LEFT -> "dodge/step_l";
            case DASH_RIGHT -> "dodge/step_r";
            case PARCOOL_VAULT -> "parcool/parcool_vault";
            case PARCOOL_SLIDE -> "parcool/parcool_slide";
            case PARCOOL_WALL_JUMP -> "parcool/parcool_wall_jump";
            case PARCOOL_CLIMB_UP -> "parcool/parcool_climb_up";
            case PARCOOL_CAT_LEAP -> "parcool/parcool_cat_leap";
            case PARCOOL_CRAWL -> "parcool/parcool_crawl";
            case PARCOOL_WALL_SLIDE -> "parcool/parcool_wall_slide";
            case PARCOOL_WALL_RUN_LEFT -> "parcool/parcool_wall_run_left";
            case PARCOOL_WALL_RUN_RIGHT -> "parcool/parcool_wall_run_right";
            case PARCOOL_CLING -> "parcool/parcool_cling";
            case PARCOOL_SKYDIVE -> "parcool/parcool_skydive";
            default -> null;
        };
    }

    private static String mapMovementClip(SaoMovementController.ActiveAction action) {
        return switch (action) {
            case DASH_FORWARD -> "sao_dash_forward";
            case DASH_BACK -> "sao_dash_back";
            case DASH_LEFT -> "sao_dash_left";
            case DASH_RIGHT -> "sao_dash_right";
            case PARCOOL_VAULT -> "parcool_vault";
            case PARCOOL_SLIDE -> "parcool_slide";
            case PARCOOL_WALL_JUMP -> "parcool_wall_jump";
            case PARCOOL_CLIMB_UP -> "parcool_climb_up";
            case PARCOOL_CAT_LEAP -> "parcool_cat_leap";
            case PARCOOL_CRAWL -> "parcool_crawl";
            case PARCOOL_WALL_SLIDE -> "parcool_wall_slide";
            case PARCOOL_WALL_RUN_LEFT -> "parcool_wall_run_left";
            case PARCOOL_WALL_RUN_RIGHT -> "parcool_wall_run_right";
            case PARCOOL_CLING -> "parcool_cling";
            case PARCOOL_SKYDIVE -> "parcool_skydive";
            default -> "sao_idle_normal";
        };
    }

    private static void renderHeldItemOnJoint(AbstractClientPlayer player, ItemStack stack, HumanoidArm arm,
                                              Matrix4f toolWorldMat, PoseStack poseStack,
                                              MultiBufferSource buffer, int packedLight) {
        renderHeldItemOnJoint(player, stack, arm, toolWorldMat, poseStack, buffer, packedLight, false);
    }

    private static void renderHeldItemOnJoint(AbstractClientPlayer player, ItemStack stack, HumanoidArm arm,
                                              Matrix4f toolWorldMat, PoseStack poseStack,
                                              MultiBufferSource buffer, int packedLight, boolean skillGlow) {
        boolean isLeft = (arm == HumanoidArm.LEFT);
        poseStack.pushPose();
        poseStack.mulPose(toolWorldMat);
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));

        if (!SaoObjWeaponRenderer.renderIfSaoWeapon(stack.getItem(), poseStack, buffer, packedLight, skillGlow)) {
            ItemDisplayContext ctx = isLeft ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
            Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer()
                    .renderItem(player, stack, ctx, isLeft, poseStack, buffer, packedLight);
        }
        poseStack.popPose();
    }
}
