package com.aincrad.engine.combat;

import com.aincrad.engine.anim.SaoEngineClip;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 3D Multi-OBB Blade Collider attached to skeletal joints (Tool_R / Tool_L).
 * Sweeps multiple boxes along the blade length across the animation step so any mob
 * the weapon passes near is accurately hit.
 */
public final class MultiOBBCollider {
    public static final MultiOBBCollider DAGGER     = new MultiOBBCollider(4, 0.45F, 0.45F, 0.70F, 0.0F, 0.0F, -0.20F);
    public static final MultiOBBCollider SWORD      = new MultiOBBCollider(4, 0.50F, 0.50F, 0.85F, 0.0F, 0.0F, -0.45F);
    public static final MultiOBBCollider RAPIER     = new MultiOBBCollider(4, 0.45F, 0.45F, 0.95F, 0.0F, 0.0F, -0.80F);
    public static final MultiOBBCollider KATANA     = new MultiOBBCollider(4, 0.52F, 0.50F, 1.10F, 0.0F, 0.0F, -0.95F);
    public static final MultiOBBCollider GREATAXE   = new MultiOBBCollider(4, 0.82F, 0.82F, 1.65F, 0.0F, 0.0F, -1.00F);
    public static final MultiOBBCollider GREATSWORD = new MultiOBBCollider(4, 0.82F, 0.82F, 1.65F, 0.0F, 0.0F, -1.00F);
    public static final MultiOBBCollider SCYTHE     = new MultiOBBCollider(4, 0.60F, 0.55F, 1.15F, 0.0F, 0.0F, -0.90F);
    public static final MultiOBBCollider SPEAR      = new MultiOBBCollider(4, 0.60F, 0.60F, 1.15F, 0.0F, 0.0F, -1.00F);
    public static final MultiOBBCollider SKILL_WIDE = new MultiOBBCollider(5, 1.20F, 1.00F, 1.50F, 0.0F, 0.0F, -0.85F);
    public static final MultiOBBCollider SKILL_SLAM = new MultiOBBCollider(5, 1.50F, 1.30F, 1.60F, 0.0F, 0.0F, -0.60F);

    public final int count;
    public final float halfX, halfY, halfZ;
    public final float centerX, centerY, centerZ;

    public MultiOBBCollider(int count, float halfX, float halfY, float halfZ, float centerX, float centerY, float centerZ) {
        this.count = count;
        this.halfX = halfX;
        this.halfY = halfY;
        this.halfZ = halfZ;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
    }

    public record HitResult(LivingEntity entity, double hitX, double hitY, double hitZ,
                            float dirX, float dirY, float dirZ) {}

    public List<LivingEntity> selectEntities(LivingEntity attacker, SaoEngineClip clip, String jointName,
                                             boolean dualHands, float prevProgress01, float currProgress01) {
        List<HitResult> res = selectHitResults(attacker, clip, jointName, dualHands, prevProgress01, currProgress01);
        List<LivingEntity> out = new ArrayList<>(res.size());
        for (HitResult hr : res) out.add(hr.entity());
        return out;
    }

    public List<HitResult> selectHitResults(LivingEntity attacker, SaoEngineClip clip, String jointName,
                                            boolean dualHands, float prevProgress01, float currProgress01) {
        List<HitResult> hits = new ArrayList<>();
        double searchRadius = Math.max(4.8, Math.abs(centerZ) + halfZ + 2.8);
        AABB broad = attacker.getBoundingBox().inflate(searchRadius);
        List<LivingEntity> candidates = attacker.level().getEntitiesOfClass(LivingEntity.class, broad,
                e -> e != attacker && e.isAlive() && !e.isSpectator());
        if (candidates.isEmpty()) return hits;

        float yawRad = (float) Math.toRadians(attacker.getYRot());
        float cosY = (float) Math.cos(yawRad);
        float sinY = (float) Math.sin(yawRad);

        int steps = Math.max(3, count);
        float[] bladeFracs = { 0.45F, 1.0F, 1.45F };
        for (int s = 0; s <= steps; s++) {
            float p = prevProgress01 + (currProgress01 - prevProgress01) * (s / (float) steps);
            float pPrev = Math.max(0.0F, p - 0.04F);
            Map<String, Matrix4f> mats = clip != null ? clip.sampleWorldMatrices(p) : null;
            Map<String, Matrix4f> prevMats = clip != null ? clip.sampleWorldMatrices(pPrev) : null;
            checkJoint(attacker, mats, prevMats, jointName, bladeFracs, cosY, sinY, candidates, hits);
            if (dualHands) {
                String other = "Tool_L".equals(jointName) ? "Tool_R" : "Tool_L";
                checkJoint(attacker, mats, prevMats, other, bladeFracs, cosY, sinY, candidates, hits);
            }
        }
        return hits;
    }

    private void checkJoint(LivingEntity attacker, Map<String, Matrix4f> mats, Map<String, Matrix4f> prevMats,
                            String jointName, float[] bladeFracs, float cosY, float sinY,
                            List<LivingEntity> candidates, List<HitResult> hits) {
        Matrix4f jMat = mats != null ? mats.get(jointName) : null;
        Matrix4f prevJMat = prevMats != null ? prevMats.get(jointName) : null;
        for (float frac : bladeFracs) {
            Vector3f localCenter = computeJointLocalCenter(jMat, frac);
            float wx = (float) attacker.getX() + (localCenter.x * cosY - localCenter.z * sinY);
            float wy = (float) attacker.getY() + localCenter.y;
            float wz = (float) attacker.getZ() + (localCenter.x * sinY + localCenter.z * cosY);

            Vector3f prevLocal = computeJointLocalCenter(prevJMat, frac);
            float pwx = (float) attacker.getX() + (prevLocal.x * cosY - prevLocal.z * sinY);
            float pwy = (float) attacker.getY() + prevLocal.y;
            float pwz = (float) attacker.getZ() + (prevLocal.x * sinY + prevLocal.z * cosY);
            float dx = wx - pwx;
            float dy = wy - pwy;
            float dz = wz - pwz;

            AABB box = new AABB(
                    wx - halfX * 0.85, wy - halfY * 0.85, wz - halfZ * 0.70,
                    wx + halfX * 0.85, wy + halfY * 0.85, wz + halfZ * 0.70
            );
            for (LivingEntity cand : candidates) {
                boolean already = false;
                for (HitResult hr : hits) {
                    if (hr.entity() == cand) { already = true; break; }
                }
                if (!already && cand.getBoundingBox().intersects(box)) {
                    AABB cb = cand.getBoundingBox();
                    double hx = Math.max(cb.minX, Math.min(cb.maxX, wx));
                    double hy = Math.max(cb.minY + 0.05, Math.min(cb.maxY - 0.05, wy));
                    double hz = Math.max(cb.minZ, Math.min(cb.maxZ, wz));
                    hits.add(new HitResult(cand, hx, hy, hz, dx, dy, dz));
                }
            }
        }
    }

    private Vector3f computeJointLocalCenter(Matrix4f jMat, float bladeFrac) {
        if (jMat != null) {
            Vector3f localOffset = new Vector3f(centerX, centerY, centerZ * bladeFrac);
            jMat.transformPosition(localOffset);
            return new Vector3f(-localOffset.x, localOffset.z, localOffset.y);
        }
        return new Vector3f(centerX, 1.1F + centerY, Math.abs(centerZ * bladeFrac) + 0.5F);
    }
}
