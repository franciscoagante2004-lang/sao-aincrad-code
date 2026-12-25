package com.aincrad.engine.anim;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime loader & shortest-arc Quaternion SLERP sampler for `.saoanim.json` clips
 * (Parkour, Dash, Jump/Fall/Land, Crouch, Empty-hand & Kirito-stance locomotion).
 */
public final class SaoAnimClip {
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final Map<String, SaoAnimClip> CACHE = new ConcurrentHashMap<>();

    private static final class Keyframe {
        final float frame;
        final String easing;
        final Quaternionf quatMc;

        Keyframe(float frame, float rx, float ry, float rz, String easing) {
            this.frame = frame;
            this.easing = easing != null ? easing : "easeInOutSine";
            Quaternionf qThree = new Quaternionf().rotationXYZ(rx * DEG_TO_RAD, ry * DEG_TO_RAD, rz * DEG_TO_RAD);
            // Three.js (+X left, +Y up, +Z fwd) -> Minecraft ModelPart (+X left, +Y down, +Z back)
            this.quatMc = new Quaternionf(qThree.x, -qThree.y, -qThree.z, qThree.w).normalize();
        }
    }

    public final String name;
    public final float fps;
    public final float durationFrames;
    public final boolean loop;
    private final Map<String, List<Keyframe>> tracks;

    private SaoAnimClip(String name, float fps, float durationFrames, boolean loop, Map<String, List<Keyframe>> tracks) {
        this.name = name;
        this.fps = fps;
        this.durationFrames = durationFrames;
        this.loop = loop;
        this.tracks = tracks;
    }

    public static SaoAnimClip get(String name) {
        if (name == null || name.isEmpty()) return null;
        return CACHE.computeIfAbsent(name, SaoAnimClip::loadFromClasspath);
    }

    private static SaoAnimClip loadFromClasspath(String name) {
        String resourcePath = "/assets/saoui/sao_anims/" + name + ".saoanim.json";
        try (InputStream is = SaoAnimClip.class.getResourceAsStream(resourcePath)) {
            if (is == null) return null;
            JsonObject root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
            float fps = root.has("fps") ? root.get("fps").getAsFloat() : 60.0F;
            float durationTicks = root.has("durationTicks") ? root.get("durationTicks").getAsFloat() : fps;
            boolean loop = root.has("loop") && root.get("loop").getAsBoolean();

            Map<String, List<Keyframe>> tracks = new HashMap<>();
            if (root.has("keyframes") && root.get("keyframes").isJsonObject()) {
                JsonObject kfs = root.getAsJsonObject("keyframes");
                for (Map.Entry<String, JsonElement> boneEntry : kfs.entrySet()) {
                    if (!boneEntry.getValue().isJsonObject()) continue;
                    List<Keyframe> list = new ArrayList<>();
                    JsonObject boneObj = boneEntry.getValue().getAsJsonObject();
                    for (Map.Entry<String, JsonElement> fEntry : boneObj.entrySet()) {
                        if (!fEntry.getValue().isJsonObject()) continue;
                        float f = Float.parseFloat(fEntry.getKey());
                        JsonObject v = fEntry.getValue().getAsJsonObject();
                        list.add(new Keyframe(
                                f,
                                getF(v, "rx"), getF(v, "ry"), getF(v, "rz"),
                                v.has("easing") ? v.get("easing").getAsString() : "easeInOutSine"
                        ));
                    }
                    list.sort(Comparator.comparingDouble(k -> k.frame));
                    if (!list.isEmpty()) tracks.put(boneEntry.getKey(), list);
                }
            }
            return new SaoAnimClip(name, fps, Math.max(1.0F, durationTicks), loop, tracks);
        } catch (Exception e) {
            return null;
        }
    }

    private static float getF(JsonObject o, String key) {
        return (o.has(key) && !o.get(key).isJsonNull()) ? o.get(key).getAsFloat() : 0.0F;
    }

    public Quaternionf sampleBoneQuat(String boneName, float progress01) {
        List<Keyframe> list = tracks.get(boneName);
        if (list == null || list.isEmpty()) return new Quaternionf();
        float f = Mth.clamp(progress01, 0.0F, 1.0F) * durationFrames;
        if (list.size() == 1 || f <= list.get(0).frame) return new Quaternionf(list.get(0).quatMc);
        Keyframe last = list.get(list.size() - 1);
        if (f >= last.frame) return new Quaternionf(last.quatMc);

        Keyframe a = list.get(0), b = last;
        for (int i = 0; i < list.size() - 1; i++) {
            if (list.get(i).frame <= f && f <= list.get(i + 1).frame) {
                a = list.get(i);
                b = list.get(i + 1);
                break;
            }
        }
        float span = Math.max(0.0001F, b.frame - a.frame);
        float t = Mth.clamp((f - a.frame) / span, 0.0F, 1.0F);
        float eased = switch (a.easing) {
            case "linear" -> t;
            case "easeOutExpo" -> t >= 1.0F ? 1.0F : 1.0F - (float) Math.pow(2.0, -9.0 * t);
            default -> -(Mth.cos((float) Math.PI * t) - 1.0F) * 0.5F;
        };
        return new Quaternionf(a.quatMc).slerp(b.quatMc, eased);
    }

    /**
     * Samples all 13 joints into the exact joint-name map expected by ArticulatedPlayerRenderer.
     */
    public Map<String, Vector3f> sampleLocalEulers(float progress01, float lookHeadY, float lookHeadX, float headTrackWeight) {
        Map<String, Vector3f> out = new HashMap<>(14);
        out.put("Root", sampleBoneQuat("root", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Chest", sampleBoneQuat("body", progress01).getEulerAnglesZYX(new Vector3f()));
        Vector3f head = sampleBoneQuat("head", progress01).getEulerAnglesZYX(new Vector3f());
        head.x = Mth.clamp(head.x + lookHeadX * headTrackWeight, -1.25F, 1.25F);
        head.y += lookHeadY * headTrackWeight;
        out.put("Head", head);
        out.put("Arm_R", sampleBoneQuat("rightArm", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Hand_R", sampleBoneQuat("rightElbow", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Tool_R", sampleBoneQuat("rightItem", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Arm_L", sampleBoneQuat("leftArm", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Hand_L", sampleBoneQuat("leftElbow", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Tool_L", sampleBoneQuat("leftItem", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Thigh_R", sampleBoneQuat("rightLeg", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Leg_R", sampleBoneQuat("rightKnee", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Thigh_L", sampleBoneQuat("leftLeg", progress01).getEulerAnglesZYX(new Vector3f()));
        out.put("Leg_L", sampleBoneQuat("leftKnee", progress01).getEulerAnglesZYX(new Vector3f()));
        return out;
    }
}
