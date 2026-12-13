package com.webswing.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.webswing.WebSwing;
import com.webswing.client.BodyPose;
import com.webswing.client.CinematicCamera;
import com.webswing.client.RemoteWebs;
import com.webswing.client.SwingController;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;

public final class WebRenderer {
    private static final ResourceLocation TEXTURE = WebSwing.id("textures/entity/web.png");
    private static final int SEGMENTS = 24;

    public static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack poseStack = context.matrixStack();
        MultiBufferSource consumers = context.consumers();
        if (mc.level == null || mc.player == null || poseStack == null || consumers == null) return;
        float pt = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Camera camera = context.camera();
        VertexConsumer buffer = consumers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        Draw draw = new Draw(buffer, poseStack.last(), camera.getPosition());

        SwingController c = SwingController.INSTANCE;
        if (c.hasWeb()) {
            Vec3 hand = camera.isDetached() ? modelHand(mc.player, c.anchor, c.usesLeftArm(), pt)
                    : firstPersonHand(camera, c.usesLeftArm());
            double progress = c.state == SwingController.State.SHOOTING
                    ? Mth.clamp((c.shotTicks + pt) / c.shotDuration, 0, 1) : 1;
            Vec3 end = hand.lerp(c.anchor, progress);
            double sag = c.state == SwingController.State.SWINGING && !c.taut
                    ? Math.min(1.5, c.ropeLength * 0.05) : 0;
            strand(draw, hand, end, sag, (1 - progress) * 0.35);
            if (progress >= 1) splat(draw, c.anchor);
        }

        CinematicCamera cam = CinematicCamera.INSTANCE;
        if (cam.looseTicks > 0) {
            strand(draw, cam.looseAnchor, cam.looseEnd, 0.6 * (1 - cam.looseTicks / 14.0), 0);
        }

        for (Map.Entry<Integer, RemoteWebs.Web> entry : RemoteWebs.ACTIVE.entrySet()) {
            Entity entity = mc.level.getEntity(entry.getKey());
            if (!(entity instanceof Player other) || other == mc.player) continue;
            RemoteWebs.Web web = entry.getValue();
            strand(draw, modelHand(other, web.anchor(), web.leftHand(), pt), web.anchor(), 0, 0);
            splat(draw, web.anchor());
        }
    }

    private static Vec3 firstPersonHand(Camera camera, boolean left) {
        Vector3f look = camera.getLookVector();
        Vector3f up = camera.getUpVector();
        Vector3f side = camera.getLeftVector();
        double s = left ? 0.34 : -0.34;
        return camera.getPosition().add(
                look.x * 0.55 + side.x * s - up.x * 0.28,
                look.y * 0.55 + side.y * s - up.y * 0.28,
                look.z * 0.55 + side.z * s - up.z * 0.28);
    }

    /** Muñeca del modelo en tercera persona, teniendo en cuenta la inclinación del cuerpo. */
    private static Vec3 modelHand(Player player, Vec3 anchor, boolean left, float pt) {
        BodyPose pose = BodyPose.of(player, pt);
        double yaw = Math.toRadians(Mth.rotLerp(pt, player.yBodyRotO, player.yBodyRot));
        double side = left ? -0.33 : 0.33;
        Vector3f shoulder = new Vector3f((float) (-Math.cos(yaw) * side), 0.5f, (float) (-Math.sin(yaw) * side));
        if (pose != null) {
            new Quaternionf().rotationTo(0f, 1f, 0f,
                    (float) pose.up().x, (float) pose.up().y, (float) pose.up().z).transform(shoulder);
        }
        Vec3 origin = player.getPosition(pt).add(shoulder.x, 0.9 + shoulder.y, shoulder.z);
        return origin.add(anchor.subtract(origin).normalize().scale(0.65));
    }

    private static void strand(Draw draw, Vec3 from, Vec3 to, double sag, double wiggle) {
        Vec3 dir = to.subtract(from);
        double length = dir.length();
        if (length < 0.05) return;
        Vec3 across = dir.cross(new Vec3(0, 1, 0));
        across = across.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : across.normalize();
        Vec3 previous = from;
        for (int i = 1; i <= SEGMENTS; i++) {
            double t = i / (double) SEGMENTS;
            double arc = Math.sin(Math.PI * t);
            Vec3 point = from.add(dir.scale(t))
                    .add(0, -sag * arc, 0)
                    .add(across.scale(Math.sin(t * 18) * wiggle * arc));
            draw.ribbon(previous, point, 0.022, (float) ((i - 1) * length / SEGMENTS), (float) (i * length / SEGMENTS));
            previous = point;
        }
    }

    private static void splat(Draw draw, Vec3 at) {
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2 / 7;
            Vec3 tip = at.add(Math.cos(a) * 0.45, Math.sin(a) * 0.45, Math.sin(a * 2) * 0.2);
            draw.ribbon(at, tip, 0.018, 0f, 0.5f);
        }
    }

    private record Draw(VertexConsumer buffer, PoseStack.Pose pose, Vec3 camera) {
        /** Cinta que siempre mira a la cámara. */
        void ribbon(Vec3 a, Vec3 b, double width, float v0, float v1) {
            Vec3 ra = a.subtract(camera);
            Vec3 rb = b.subtract(camera);
            Vec3 side = rb.subtract(ra).cross(ra).normalize().scale(width);
            int light = LevelRenderer.getLightColor(Minecraft.getInstance().level, BlockPos.containing(a));
            vertex(ra.add(side), 0, v0, light);
            vertex(ra.subtract(side), 1, v0, light);
            vertex(rb.subtract(side), 1, v1, light);
            vertex(rb.add(side), 0, v1, light);
        }

        private void vertex(Vec3 p, float u, float v, int light) {
            buffer.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                    .setColor(255, 255, 255, 255)
                    .setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, 0f, 1f, 0f);
        }
    }
}
