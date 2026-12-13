package com.webswing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Datos de pose de un jugador (propio o ajeno) que está usando la telaraña. */
public record BodyPose(Vec3 up, Vec3 anchor, boolean leftHand, boolean zip, Vec3 velocity, float weight) {

    public static BodyPose of(Entity entity, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (entity == mc.player) {
            CinematicCamera cam = CinematicCamera.INSTANCE;
            SwingController c = SwingController.INSTANCE;
            float weight = (float) cam.weight(partialTick);
            if (weight < 0.02f) return null;
            return new BodyPose(cam.bodyUp(partialTick), c.hasWeb() ? c.anchor : null, c.usesLeftArm(),
                    c.state == SwingController.State.ZIPPING, c.velocity(), weight);
        }
        RemoteWebs.Web web = RemoteWebs.ACTIVE.get(entity.getId());
        if (web == null) return null;
        Vec3 rope = web.anchor().subtract(entity.getPosition(partialTick).add(0, 1, 0)).normalize();
        Vec3 up = new Vec3(0, 1, 0).lerp(rope, 0.8);
        if (up.y < 0.25) up = new Vec3(up.x, 0.25, up.z);
        return new BodyPose(up.normalize(), web.anchor(), web.leftHand(), false,
                entity.position().subtract(entity.xOld, entity.yOld, entity.zOld), 1f);
    }
}
