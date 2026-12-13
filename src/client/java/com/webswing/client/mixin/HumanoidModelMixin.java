package com.webswing.client.mixin;

import com.webswing.client.BodyPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void webswing$pose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                               float headYaw, float headPitch, CallbackInfo ci) {
        if (!(entity instanceof Player)) return;
        float partialTick = Mth.clamp(ageInTicks - entity.tickCount, 0f, 1f);
        BodyPose pose = BodyPose.of(entity, partialTick);
        if (pose == null) return;

        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        float w = pose.weight();
        float vy = (float) pose.velocity().y;
        ModelPart shooting = pose.leftHand() ? model.leftArm : model.rightArm;
        ModelPart free = pose.leftHand() ? model.rightArm : model.leftArm;
        float freeSide = pose.leftHand() ? 1f : -1f; // signo de zRot que abre ese brazo

        if (pose.anchor() != null) {
            // Dirección al anclaje en el sistema de referencia del cuerpo ya inclinado.
            Vec3 d = pose.anchor().subtract(entity.getPosition(partialTick).add(0, 1.4, 0)).normalize();
            Vector3f local = new Vector3f((float) d.x, (float) d.y, (float) d.z);
            new Quaternionf().rotationTo(0f, 1f, 0f,
                    (float) pose.up().x, (float) pose.up().y, (float) pose.up().z).conjugate().transform(local);
            float yaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot) * Mth.DEG_TO_RAD;
            float forward = -Mth.sin(yaw) * local.x + Mth.cos(yaw) * local.z;
            float right = -Mth.cos(yaw) * local.x - Mth.sin(yaw) * local.z;
            float armX = (float) -Math.acos(Mth.clamp(-local.y, -1f, 1f));
            float armY = (float) Math.atan2(right, forward);
            webswing$blend(shooting, armX, armY, 0f, w);
            if (pose.zip()) {
                webswing$blend(free, armX, armY, 0f, w);
                webswing$blend(model.rightLeg, 0.5f, 0f, 0.05f, w);
                webswing$blend(model.leftLeg, 0.2f, 0f, -0.05f, w);
            } else {
                webswing$blend(free, 0.7f, 0f, 0.55f * freeSide, w);
                float swing = Mth.clamp(-vy * 0.55f, -0.8f, 0.8f); // bajando: atrás; subiendo: delante
                webswing$blend(model.rightLeg, swing + 0.2f, 0f, 0.06f, w);
                webswing$blend(model.leftLeg, swing - 0.55f, 0f, -0.08f, w);
            }
        } else {
            boolean dive = vy < -0.9f;
            float spread = dive ? 0.18f : 0.8f;
            float back = dive ? 0.3f : 0.55f;
            webswing$blend(model.rightArm, back, 0f, spread, w);
            webswing$blend(model.leftArm, back, 0f, -spread, w);
            webswing$blend(model.rightLeg, dive ? 0.1f : -0.35f, 0f, 0.1f, w);
            webswing$blend(model.leftLeg, dive ? 0.15f : 0.45f, 0f, -0.1f, w);
        }
        model.hat.copyFrom(model.head);
    }

    private static void webswing$blend(ModelPart part, float x, float y, float z, float w) {
        part.xRot = Mth.lerp(w, part.xRot, x);
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }
}
