package com.webswing.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.webswing.client.BodyPose;
import com.webswing.client.WebConfig;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inclina todo el cuerpo alrededor de la cintura, alineado con la telaraña. */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at = @At("HEAD"))
    private void webswing$tilt(AbstractClientPlayer player, PoseStack poseStack, float bob, float bodyYaw,
                               float partialTick, float scale, CallbackInfo ci) {
        BodyPose pose = BodyPose.of(player, partialTick);
        if (pose == null) return;
        Quaternionf tilt = new Quaternionf().rotationTo(0f, 1f, 0f,
                (float) pose.up().x, (float) pose.up().y, (float) pose.up().z);
        Quaternionf blended = new Quaternionf().slerp(tilt, (float) (pose.weight() * Math.min(1, WebConfig.bodyTilt)));
        poseStack.translate(0.0, 0.9, 0.0);
        poseStack.mulPose(blended);
        poseStack.translate(0.0, -0.9, 0.0);
    }
}
