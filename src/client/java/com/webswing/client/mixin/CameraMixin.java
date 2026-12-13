package com.webswing.client.mixin;

import com.webswing.client.CinematicCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setPosition(Vec3 position);

    @Shadow protected abstract void setRotation(float yRot, float xRot);

    @Shadow public abstract Vec3 getPosition();

    @Shadow public abstract float getXRot();

    @Shadow public abstract float getYRot();

    @Inject(method = "setup", at = @At("TAIL"))
    private void webswing$cinematic(BlockGetter level, Entity entity, boolean detached, boolean mirrored,
                                    float partialTick, CallbackInfo ci) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || entity != player) return;
        CinematicCamera cam = CinematicCamera.INSTANCE;

        float pitch = cam.pitch(partialTick) * (mirrored ? -1 : 1);
        if (Math.abs(pitch) > 0.01f) {
            setRotation(getYRot(), Mth.clamp(getXRot() + pitch, -90, 90));
        }
        if (detached) {
            setPosition(cam.thirdPerson(player, getPosition(), partialTick));
        } else {
            double dip = cam.dip(partialTick);
            if (Math.abs(dip) > 0.001) setPosition(getPosition().add(0, -dip, 0));
        }
    }
}
