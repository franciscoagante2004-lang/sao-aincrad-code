package com.aincrad.engine.anim;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight native skeletal animation loader & 20-joint armature solver for SAO: Aincrad.
 * Reads `assets/saoui/animmodels/biped.json` and `assets/saoui/animmodels/animations/biped/*.json`
 * directly in quaternion + translation space (matching Epic Fight's Armature & JointTransform).
 */
public final class SaoEngineClip {
    private static final Map<String, SaoEngineClip> CACHE = new ConcurrentHashMap<>();

    public static final int JOINT_COUNT = 20;
    public static final Matrix3f BASIS_C = new Matrix3f(
            -1.0F, 0.0F, 0.0F,
             0.0F, 0.0F, 1.0F,
             0.0F, 1.0F, 0.0F
    );
    public static final Matrix3f BASIS_CT = new Matrix3f(BASIS_C).transpose();

    public static final List<String> ORDERED_JOINTS = new ArrayList<>(JOINT_COUNT);
    public static final Map<String, Integer> JOINT_INDEX = new HashMap<>();
    private static final Map<String, Matrix4f> BIND_LOCAL = new HashMap<>();
    private static final Map<String, JointTransform> BIND_LOCAL_JT = new HashMap<>();
    private static final Map<String, String> PARENT_MAP = new HashMap<>();
    private static final Map<String, Matrix4f> BIND_WORLD = new HashMap<>();
    private static final Map<String, Matrix4f> BIND_WORLD_INV = new HashMap<>();
    private static boolean bindLoaded = false;

    public static final class JointTransform {
        public final Vector3f pos;
        public final Quaternionf rot;

        public JointTransform(Vector3f pos, Quaternionf rot) {
            this.pos = new Vector3f(pos);
            this.rot = new Quaternionf(rot).normalize();
        }

        public JointTransform(JointTransform other) {
            this.pos = new Vector3f(other.pos);
            this.rot = new Quaternionf(other.rot);
        }

        public Matrix4f toMatrix(Matrix4f dst) {
            return dst.translationRotate(pos, rot);
        }

        public static JointTransform lerp(JointTransform a, JointTransform b, float alpha) {
            Vector3f p = new Vector3f(a.pos).lerp(b.pos, alpha);
            Quaternionf q = new Quaternionf(a.rot).slerp(b.rot, alpha);
            return new JointTransform(p, q);
        }
    }

    private static final class JointTrack {
        final float[] times;
        final Quaternionf[] rots;
        final Vector3f[] pos;

        JointTrack(float[] times, Quaternionf[] rots, Vector3f[] pos) {
            this.times = times;
            this.rots = rots;
            this.pos = pos;
        }
    }

    public final String name;
    public final float maxTimeSec;
    private final Map<String, JointTrack> tracks;

    private SaoEngineClip(String name, float maxTimeSec, Map<String, JointTrack> tracks) {
        this.name = name;
        this.maxTimeSec = maxTimeSec;
        this.tracks = tracks;
    }

    public static synchronized void ensureBindLoaded() {
        if (bindLoaded) return;
        bindLoaded = true;
        try (InputStream is = SaoEngineClip.class.getResourceAsStream("/assets/saoui/animmodels/biped.json")) {
            if (is == null) return;
            JsonObject root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray hierarchy = root.getAsJsonObject("armature").getAsJsonArray("hierarchy");
            walkBind(hierarchy.get(0).getAsJsonObject(), null);
            for (String k : BIND_LOCAL.keySet()) {
                computeBindWorld(k);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void walkBind(JsonObject node, String parent) {
        String jname = node.get("name").getAsString();
        Matrix4f local = parseMat4RowMajor(node.getAsJsonArray("transform"));
        JOINT_INDEX.put(jname, ORDERED_JOINTS.size());
        ORDERED_JOINTS.add(jname);
        BIND_LOCAL.put(jname, local);
        BIND_LOCAL_JT.put(jname, new JointTransform(
                local.getTranslation(new Vector3f()),
                local.getNormalizedRotation(new Quaternionf())));
        PARENT_MAP.put(jname, parent);
        if (node.has("children")) {
            for (JsonElement c : node.getAsJsonArray("children")) {
                walkBind(c.getAsJsonObject(), jname);
            }
        }
    }

    private static Matrix4f computeBindWorld(String jname) {
        Matrix4f cached = BIND_WORLD.get(jname);
        if (cached != null) return cached;
        String p = PARENT_MAP.get(jname);
        Matrix4f local = BIND_LOCAL.get(jname);
        Matrix4f world = (p == null) ? new Matrix4f(local) : new Matrix4f(computeBindWorld(p)).mul(local);
        BIND_WORLD.put(jname, world);
        BIND_WORLD_INV.put(jname, new Matrix4f(world).invert());
        return world;
    }

    private static Matrix4f parseMat4RowMajor(JsonArray arr) {
        float[] m = new float[16];
        for (int i = 0; i < 16; i++) m[i] = arr.get(i).getAsFloat();
        return new Matrix4f(
                m[0], m[4], m[8],  m[12],
                m[1], m[5], m[9],  m[13],
                m[2], m[6], m[10], m[14],
                m[3], m[7], m[11], m[15]
        );
    }

    public static SaoEngineClip get(String pathOrName) {
        if (pathOrName == null || pathOrName.isEmpty()) return null;
        return CACHE.computeIfAbsent(pathOrName, SaoEngineClip::load);
    }

    private static SaoEngineClip load(String pathOrName) {
        ensureBindLoaded();
        String clean = pathOrName.endsWith(".json") ? pathOrName : pathOrName + ".json";
        InputStream is = SaoEngineClip.class.getResourceAsStream("/assets/saoui/animmodels/animations/biped/" + clean);
        if (is == null) {
            is = SaoEngineClip.class.getResourceAsStream("/assets/saoui/animmodels/ef_animations/" + clean);
        }
        try (InputStream stream = is) {
            if (stream == null) return null;
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray animArr = root.getAsJsonArray("animation");
            if (animArr == null) return null;
            Map<String, JointTrack> tracks = new HashMap<>();
            float maxT = 0.0F;
            for (JsonElement el : animArr) {
                JsonObject jo = el.getAsJsonObject();
                String jname = jo.get("name").getAsString();
                JsonArray tArr = jo.getAsJsonArray("time");
                JsonArray trArr = jo.getAsJsonArray("transform");
                int n = tArr.size();
                if (n == 0) continue;
                float[] times = new float[n];
                Quaternionf[] rots = new Quaternionf[n];
                Vector3f[] pos = new Vector3f[n];
                for (int i = 0; i < n; i++) {
                    times[i] = tArr.get(i).getAsFloat();
                    if (times[i] > maxT) maxT = times[i];
                    Matrix4f mat = parseMat4RowMajor(trArr.get(i).getAsJsonArray());
                    rots[i] = mat.getNormalizedRotation(new Quaternionf());
                    pos[i] = mat.getTranslation(new Vector3f());
                }
                tracks.put(jname, new JointTrack(times, rots, pos));
            }
            return new SaoEngineClip(pathOrName, Math.max(0.05F, maxT), tracks);
        } catch (JsonSyntaxException | IllegalStateException ignored) {
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Extracts the Root/Coord bone displacement (dRight, dForward, dUp) between two normalized progress values.
     */
    public Vector3f sampleRootDelta(float prevProg01, float currProg01) {
        JointTrack coordTrack = tracks.get("Coord");
        JointTrack rootTrack = (coordTrack != null && coordTrack.times.length >= 2) ? coordTrack : tracks.get("Root");
        if (rootTrack == null || rootTrack.times.length < 2) return new Vector3f();
        float t0 = Mth.clamp(prevProg01, 0.0F, 1.0F) * maxTimeSec;
        float t1 = Mth.clamp(currProg01, 0.0F, 1.0F) * maxTimeSec;
        Vector3f p0 = sampleTrackPos(rootTrack, t0);
        Vector3f p1 = sampleTrackPos(rootTrack, t1);
        Vector3f d = p1.sub(p0);
        // EF (+X right, +Y forward, +Z up) -> return (dSideRight, dForward, dUp)
        return new Vector3f(-d.x, d.y, d.z);
    }

    private static Vector3f sampleTrackPos(JointTrack tr, float t) {
        int n = tr.times.length;
        if (t <= tr.times[0]) return new Vector3f(tr.pos[0]);
        if (t >= tr.times[n - 1]) return new Vector3f(tr.pos[n - 1]);
        int lo = 0, hi = n - 1;
        while (lo + 1 < hi) {
            int mid = (lo + hi) >>> 1;
            if (tr.times[mid] <= t) lo = mid;
            else hi = mid;
        }
        float alpha = (t - tr.times[lo]) / Math.max(1e-6F, tr.times[hi] - tr.times[lo]);
        return new Vector3f(tr.pos[lo]).lerp(tr.pos[hi], alpha);
    }

    public Map<String, Matrix4f> sampleWorldMatrices(float progress01) {
        ensureBindLoaded();
        if (BIND_LOCAL.isEmpty()) return Map.of();

        float t = Mth.clamp(progress01, 0.0F, 1.0F) * maxTimeSec;
        JointTrack coordTr = tracks.get("Coord");
        Quaternionf coordRot = coordTr != null ? sampleTrackJT(coordTr, t).rot : null;

        Map<String, Matrix4f> localMats = new HashMap<>(BIND_LOCAL.size());
        for (Map.Entry<String, Matrix4f> e : BIND_LOCAL.entrySet()) {
            String jname = e.getKey();
            JointTrack tr = tracks.get(jname);
            Matrix4f mat = tr == null ? new Matrix4f(e.getValue()) : sampleTrack(tr, t);
            if ("Root".equals(jname) && coordRot != null) {
                mat = new Matrix4f().rotation(coordRot).mul(mat);
            }
            localMats.put(jname, mat);
        }
        Map<String, Matrix4f> worldMats = new HashMap<>(localMats.size());
        for (String jname : localMats.keySet()) {
            computeWorld(jname, localMats, worldMats);
        }
        return worldMats;
    }

    public Map<String, Vector3f> sampleLocalEulers(float progress01, float lookHeadY, float lookHeadX, float headTrackWeight) {
        Map<String, Matrix4f> worldMats = sampleWorldMatrices(progress01);
        if (worldMats.isEmpty()) return Map.of();

        Map<String, Matrix3f> rDelta = new HashMap<>(worldMats.size());
        for (String jname : worldMats.keySet()) {
            Matrix3f rCur = worldMats.get(jname).get3x3(new Matrix3f());
            Matrix3f rBindT = BIND_WORLD.get(jname).get3x3(new Matrix3f()).transpose();
            rDelta.put(jname, rCur.mul(rBindT));
        }

        Map<String, Vector3f> out = new HashMap<>();
        out.put("Root", toMcEuler(rDelta, "Root", null));
        out.put("Chest", toMcEuler(rDelta, "Chest", "Root"));
        Vector3f head = toMcEuler(rDelta, "Head", "Chest");
        head.x = Mth.clamp(head.x + lookHeadX * headTrackWeight, -1.25F, 1.25F);
        head.y += lookHeadY * headTrackWeight;
        out.put("Head", head);
        out.put("Arm_R", toMcEuler(rDelta, "Arm_R", "Chest"));
        out.put("Hand_R", toMcEuler(rDelta, "Hand_R", "Arm_R"));
        out.put("Tool_R", toMcEuler(rDelta, "Tool_R", "Hand_R"));
        out.put("Arm_L", toMcEuler(rDelta, "Arm_L", "Chest"));
        out.put("Hand_L", toMcEuler(rDelta, "Hand_L", "Arm_L"));
        out.put("Tool_L", toMcEuler(rDelta, "Tool_L", "Hand_L"));
        out.put("Thigh_R", toMcEuler(rDelta, "Thigh_R", "Root"));
        out.put("Leg_R", toMcEuler(rDelta, "Leg_R", "Thigh_R"));
        out.put("Thigh_L", toMcEuler(rDelta, "Thigh_L", "Root"));
        out.put("Leg_L", toMcEuler(rDelta, "Leg_L", "Thigh_L"));
        return out;
    }

    private static Matrix4f sampleTrack(JointTrack tr, float t) {
        int n = tr.times.length;
        if (t <= tr.times[0]) return new Matrix4f().translationRotate(tr.pos[0], tr.rots[0]);
        if (t >= tr.times[n - 1]) return new Matrix4f().translationRotate(tr.pos[n - 1], tr.rots[n - 1]);
        int lo = 0, hi = n - 1;
        while (lo + 1 < hi) {
            int mid = (lo + hi) >>> 1;
            if (tr.times[mid] <= t) lo = mid;
            else hi = mid;
        }
        float alpha = (t - tr.times[lo]) / Math.max(1e-6F, tr.times[hi] - tr.times[lo]);
        Quaternionf q = new Quaternionf(tr.rots[lo]).slerp(tr.rots[hi], alpha);
        Vector3f p = new Vector3f(tr.pos[lo]).lerp(tr.pos[hi], alpha);
        return new Matrix4f().translationRotate(p, q);
    }

    /**
     * Samples all 20 joints into a local Pose (JointTransform per joint) in quaternion + translation space.
     */
    public Map<String, JointTransform> sampleLocalPose(float progress01, float lookHeadY, float lookHeadX, float headTrackWeight) {
        ensureBindLoaded();
        if (ORDERED_JOINTS.isEmpty()) return Map.of();

        float t = Mth.clamp(progress01, 0.0F, 1.0F) * maxTimeSec;
        JointTrack coordTr = tracks.get("Coord");
        Quaternionf coordRot = coordTr != null ? sampleTrackJT(coordTr, t).rot : null;

        Map<String, JointTransform> pose = new HashMap<>(ORDERED_JOINTS.size());
        for (String jname : ORDERED_JOINTS) {
            JointTrack tr = tracks.get(jname);
            JointTransform jt = (tr == null) ? new JointTransform(BIND_LOCAL_JT.get(jname)) : sampleTrackJT(tr, t);
            if ("Root".equals(jname) && coordRot != null) {
                Vector3f rotatedPos = coordRot.transform(new Vector3f(jt.pos));
                Quaternionf rotatedRot = new Quaternionf(coordRot).mul(jt.rot).normalize();
                jt = new JointTransform(rotatedPos, rotatedRot);
            }
            pose.put(jname, jt);
        }
        if (headTrackWeight > 0.001F) {
            JointTransform headJt = pose.get("Head");
            if (headJt != null) {
                float pitch = Mth.clamp(lookHeadX * headTrackWeight, -1.05F, 1.05F);
                float yaw = Mth.clamp(lookHeadY * headTrackWeight, -1.25F, 1.25F);
                headJt.rot.rotateY(-yaw).rotateX(-pitch).normalize();
            }
        }
        return pose;
    }

    private static JointTransform sampleTrackJT(JointTrack tr, float t) {
        int n = tr.times.length;
        if (t <= tr.times[0]) return new JointTransform(tr.pos[0], tr.rots[0]);
        if (t >= tr.times[n - 1]) return new JointTransform(tr.pos[n - 1], tr.rots[n - 1]);
        int lo = 0, hi = n - 1;
        while (lo + 1 < hi) {
            int mid = (lo + hi) >>> 1;
            if (tr.times[mid] <= t) lo = mid;
            else hi = mid;
        }
        float alpha = (t - tr.times[lo]) / Math.max(1e-6F, tr.times[hi] - tr.times[lo]);
        Quaternionf q = new Quaternionf(tr.rots[lo]).slerp(tr.rots[hi], alpha);
        Vector3f p = new Vector3f(tr.pos[lo]).lerp(tr.pos[hi], alpha);
        return new JointTransform(p, q);
    }

    /**
     * Exact mathematical inverse of `toMcEuler`: converts Minecraft local ZYX Euler angles
     * (from .saoanim.json clips) into a 20-joint Pose in Epic Fight's armature space.
     */
    public static Map<String, JointTransform> fromMcEulers(Map<String, Vector3f> mcEulers) {
        ensureBindLoaded();
        Map<String, Matrix3f> rDelta = new HashMap<>(ORDERED_JOINTS.size());
        Map<String, Matrix3f> rWorld = new HashMap<>(ORDERED_JOINTS.size());
        Map<String, JointTransform> pose = new HashMap<>(ORDERED_JOINTS.size());

        for (String jname : ORDERED_JOINTS) {
            Vector3f e = mcEulers.get(jname);
            Matrix3f rLocalEf = new Matrix3f();
            if (e != null) {
                Quaternionf qMc = new Quaternionf().rotationZYX(e.z, e.y, e.x);
                Quaternionf qThree = new Quaternionf(qMc.x, -qMc.y, -qMc.z, qMc.w);
                Matrix3f rSao = qThree.get(new Matrix3f());
                rLocalEf.set(BASIS_CT).mul(rSao).mul(BASIS_C);
            }

            String parent = PARENT_MAP.get(jname);
            Matrix3f rd = (parent == null)
                    ? new Matrix3f(rLocalEf)
                    : new Matrix3f(rDelta.get(parent)).mul(rLocalEf);
            rDelta.put(jname, rd);

            Matrix3f bindW = BIND_WORLD.get(jname).get3x3(new Matrix3f());
            Matrix3f rw = new Matrix3f(rd).mul(bindW);
            rWorld.put(jname, rw);

            Matrix3f rLocal = (parent == null)
                    ? new Matrix3f(rw)
                    : new Matrix3f(rWorld.get(parent)).transpose().mul(rw);

            JointTransform bind = BIND_LOCAL_JT.get(jname);
            pose.put(jname, new JointTransform(bind.pos, new Quaternionf().setFromNormalized(rLocal)));
        }
        return pose;
    }

    public static Map<String, JointTransform> blendPose(Map<String, JointTransform> from,
                                                        Map<String, JointTransform> to, float alpha) {
        ensureBindLoaded();
        Map<String, JointTransform> out = new HashMap<>(ORDERED_JOINTS.size());
        for (String jname : ORDERED_JOINTS) {
            JointTransform a = from != null ? from.get(jname) : null;
            JointTransform b = to != null ? to.get(jname) : null;
            if (a == null) a = BIND_LOCAL_JT.get(jname);
            if (b == null) b = BIND_LOCAL_JT.get(jname);
            out.put(jname, JointTransform.lerp(a, b, alpha));
        }
        return out;
    }

    /**
     * Epic Fight Armature.getPoseAsTransformMatrix equivalent:
     * Computes world matrices for all 20 joints and skinning matrices (worldMat * bindWorldInv).
     */
    public static void computeArmatureMatrices(Map<String, JointTransform> localPose,
                                                Matrix4f[] outWorldMats, Matrix4f[] outSkinMats) {
        ensureBindLoaded();
        Matrix4f tmpLocal = new Matrix4f();
        for (int i = 0; i < ORDERED_JOINTS.size(); i++) {
            String jname = ORDERED_JOINTS.get(i);
            JointTransform jt = localPose.get(i == 0 ? "Root" : jname);
            if (jt != null) {
                if (i == 0) {
                    // Keep vertical Root bob/crouch (Z in Epic Fight) but zero horizontal X/Y so mesh never snaps back after entity moves!
                    new JointTransform(new Vector3f(0.0F, 0.0F, jt.pos.z), jt.rot).toMatrix(tmpLocal);
                } else {
                    jt.toMatrix(tmpLocal);
                }
            } else {
                tmpLocal.set(BIND_LOCAL.get(jname));
            }
            String parent = PARENT_MAP.get(jname);
            if (parent == null) {
                outWorldMats[i].set(tmpLocal);
            } else {
                int pIdx = JOINT_INDEX.get(parent);
                outWorldMats[i].set(outWorldMats[pIdx]).mul(tmpLocal);
            }
            outSkinMats[i].set(outWorldMats[i]).mul(BIND_WORLD_INV.get(jname));
        }
    }

    private static Matrix4f computeWorld(String jname, Map<String, Matrix4f> local, Map<String, Matrix4f> world) {
        Matrix4f cached = world.get(jname);
        if (cached != null) return cached;
        String p = PARENT_MAP.get(jname);
        Matrix4f m = local.get(jname);
        Matrix4f w = (p == null) ? new Matrix4f(m) : new Matrix4f(computeWorld(p, local, world)).mul(m);
        world.put(jname, w);
        return w;
    }

    private static Vector3f toMcEuler(Map<String, Matrix3f> rDelta, String joint, String parent) {
        Matrix3f rLocalEf = (parent == null)
                ? new Matrix3f(rDelta.get(joint))
                : new Matrix3f(rDelta.get(parent)).transpose().mul(rDelta.get(joint));
        Matrix3f rSao = new Matrix3f(BASIS_C).mul(rLocalEf).mul(BASIS_CT);
        Quaternionf qThree = new Quaternionf().setFromNormalized(rSao);
        Quaternionf qMc = new Quaternionf(qThree.x, -qThree.y, -qThree.z, qThree.w);
        return qMc.getEulerAnglesZYX(new Vector3f());
    }
}
