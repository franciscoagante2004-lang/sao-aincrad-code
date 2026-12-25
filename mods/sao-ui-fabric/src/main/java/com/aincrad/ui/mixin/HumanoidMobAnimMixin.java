package com.aincrad.ui.mixin;

import com.aincrad.engine.anim.SaoEngineClip;
import com.aincrad.ui.combat.SaoMobReactionManager;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Applies Epic Fight's articulated hit_short, hit_long, and knockdown animations
 * to HumanoidModel mobs when staggered or knocked down.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidMobAnimMixin<T extends HumanoidRenderState> {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void sao$applyMobHitReactionAnim(T state, CallbackInfo ci) {
        int id = SaoMobReactionManager.getCurrentRenderEntityId();
        if (id <= 0) return;

        SaoMobReactionManager.ClientReaction cr = SaoMobReactionManager.getClientReaction(id);
        if (cr == null || cr.clipPath == null) return;

        SaoEngineClip clip = SaoEngineClip.get(cr.clipPath);
        if (clip == null) return;

        float p = SaoMobReactionManager.getClientReactionProgress01(cr);
        float weight = p < 0.78F ? 1.0F : Mth.clamp((1.0F - p) / 0.22F, 0.0F, 1.0F);
        Map<String, SaoEngineClip.JointTransform> pose = clip.sampleLocalPose(p, 0.0F, 0.0F, 0.0F);
        if (pose == null || pose.isEmpty()) return;

        applyJointToPart(pose.get("Head"), this.head, weight);
        applyJointToPart(pose.get("Chest"), this.body, weight * 0.75F);
        applyJointToPart(pose.get("Shoulder_R"), this.rightArm, weight);
        applyJointToPart(pose.get("Shoulder_L"), this.leftArm, weight);
        applyJointToPart(pose.get("Thigh_R"), this.rightLeg, weight);
        applyJointToPart(pose.get("Thigh_L"), this.leftLeg, weight);
    }

    @Unique
    private static void applyJointToPart(SaoEngineClip.JointTransform jt, ModelPart part, float weight) {
        if (jt == null || part == null || weight <= 0.01F) return;
        Matrix3f efMat = new Matrix3f().rotation(jt.rot);
        Matrix3f mcMat = new Matrix3f(SaoEngineClip.BASIS_C).mul(efMat).mul(SaoEngineClip.BASIS_CT);
        Vector3f euler = mcMat.getEulerAnglesZYX(new Vector3f());
        part.xRot = Mth.lerp(weight, part.xRot, euler.x);
        part.yRot = Mth.lerp(weight, part.yRot, euler.y);
        part.zRot = Mth.lerp(weight, part.zRot, euler.z);
    }
}
