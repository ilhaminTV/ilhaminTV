package com.webswing.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.webswing.client.CinematicCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void webswing$fov(Camera camera, float partialTick, boolean useFovSetting,
                              CallbackInfoReturnable<Double> cir) {
        if (useFovSetting) {
            double extra = CinematicCamera.INSTANCE.fov(partialTick);
            if (Math.abs(extra) > 0.01) cir.setReturnValue(Math.min(150.0, cir.getReturnValue() + extra));
        }
    }

    /** bobHurt es donde Minecraft ya inclina la cámara al recibir daño: añadimos ahí el alabeo. */
    @Inject(method = "bobHurt", at = @At("HEAD"))
    private void webswing$roll(PoseStack poseStack, float partialTick, CallbackInfo ci) {
        float roll = CinematicCamera.INSTANCE.roll(partialTick);
        if (Math.abs(roll) > 0.01f) poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
    }
}
