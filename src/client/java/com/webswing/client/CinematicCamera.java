package com.webswing.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Calcula cada tick hacia dónde "quiere" ir la cámara y los mixins lo aplican interpolado
 * en cada fotograma.
 */
public final class CinematicCamera {
    public static final CinematicCamera INSTANCE = new CinematicCamera();
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private final Spring roll = new Spring(0.07, 0.34);
    private final Spring fov = new Spring(0.09, 0.40);
    private final Spring distance = new Spring(0.045, 0.34);
    private final Spring lagX = new Spring(0.06, 0.38);
    private final Spring lagY = new Spring(0.06, 0.38);
    private final Spring lagZ = new Spring(0.06, 0.38);
    private final Spring dip = new Spring(0.12, 0.34);
    private final Spring pitch = new Spring(0.06, 0.40);
    private final Spring weight = new Spring(0.10, 0.45);

    private Vec3 bodyUp = UP;
    private Vec3 previousBodyUp = UP;
    private Vec3 previousVelocity = Vec3.ZERO;
    private float expectedYaw;
    private int mouseIdle;
    public double speed;

    // telaraña soltada que cae
    public Vec3 looseAnchor;
    public Vec3 looseEnd;
    public Vec3 looseVelocity = Vec3.ZERO;
    public int looseTicks;

    private WindSound wind;

    public void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) {
            reset();
            return;
        }
        SwingController c = SwingController.INSTANCE;
        boolean active = c.state != SwingController.State.NONE;
        Vec3 v = active ? c.velocity() : Vec3.ZERO;
        speed = v.length();

        double yaw = Math.toRadians(p.getYRot() + (mc.options.getCameraType().isMirrored() ? 180 : 0));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));

        double wantedRoll = 0;
        Vec3 wantedUp = UP;
        if (active) {
            // Inclinación por el giro de la trayectoria.
            Vec3 a = previousVelocity.multiply(1, 0, 1);
            Vec3 b = v.multiply(1, 0, 1);
            if (a.length() > 0.3 && b.length() > 0.3) {
                double turn = Math.atan2(a.x * b.z - a.z * b.x, a.x * b.x + a.z * b.z);
                wantedRoll += Mth.clamp(Math.toDegrees(turn) * 2.0, -8, 8);
            }
            if (c.state == SwingController.State.SWINGING) {
                // El cuerpo cuelga de la telaraña, y la cabeza se inclina con él.
                Vec3 rope = c.anchor.subtract(p.position().add(0, 1, 0)).normalize();
                wantedRoll += Math.toDegrees(Math.asin(Mth.clamp(rope.dot(right), -1, 1))) * 0.4;
                wantedUp = UP.lerp(rope, 0.8);
            } else {
                Vec3 flat = v.multiply(1, 0, 1);
                double lean = 0.45 + Math.max(0, -v.y) * 0.45;
                wantedUp = UP.add(flat.scale(lean));
            }
        }
        if (wantedUp.y < 0.25) wantedUp = new Vec3(wantedUp.x, 0.25, wantedUp.z);
        previousBodyUp = bodyUp;
        bodyUp = bodyUp.lerp(wantedUp.normalize(), 0.22).normalize();

        roll.tick(Mth.clamp(wantedRoll, -16, 16) * WebConfig.cameraRoll);
        fov.tick(Mth.clamp((speed - 0.45) * 15, 0, 26) * WebConfig.cameraFov * mc.options.fovEffectScale().get());
        double motion = WebConfig.cameraMotion;
        distance.tick(Mth.clamp(speed * 1.35, 0, 3.0) * motion);
        Vec3 lag = v.scale(-0.8);
        if (lag.length() > 2.0) lag = lag.normalize().scale(2.0);
        lagX.tick(lag.x * motion);
        lagY.tick(lag.y * motion);
        lagZ.tick(lag.z * motion);
        dip.tick(Mth.clamp((c.tension - 1.0) * 0.09, 0, 0.24) * motion);
        pitch.tick(active && !p.onGround() ? Mth.clamp(-v.y * 3.2, -4, 4) * motion : 0);
        weight.tick(active && (!p.onGround() || c.hasWeb()) ? 1 : 0);
        previousVelocity = v;

        if (looseTicks > 0) {
            looseTicks--;
            looseVelocity = looseVelocity.add(0, -0.05, 0).scale(0.92);
            looseEnd = looseEnd.add(looseVelocity);
        }

        if (speed > 0.6 && (wind == null || wind.isStopped())) {
            wind = new WindSound(p);
            mc.getSoundManager().play(wind);
        }
    }

    /** Gira suavemente la vista hacia donde vas cuando no estás moviendo el ratón. */
    public void autoTurn(LocalPlayer p, Vec3 v) {
        if (Math.abs(Mth.wrapDegrees(p.getYRot() - expectedYaw)) > 0.4f) mouseIdle = 0;
        else mouseIdle++;
        if (mouseIdle > 14 && v.horizontalDistance() > 0.55) {
            float wanted = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
            float diff = Mth.wrapDegrees(wanted - p.getYRot());
            if (Math.abs(diff) < 100) {
                float step = (float) (Mth.clamp(diff * 0.05f, -1.6f, 1.6f) * WebConfig.autoTurn);
                p.setYRot(p.getYRot() + step);
            }
        }
        expectedYaw = p.getYRot();
    }

    public void kick(double fovImpulse, double dipImpulse) {
        fov.push(fovImpulse * 0.35 * WebConfig.cameraFov);
        dip.push(dipImpulse * WebConfig.cameraMotion);
    }

    public void letGo(Vec3 anchor, LocalPlayer p) {
        looseAnchor = anchor;
        looseEnd = p.position().add(0, 1.2, 0);
        looseVelocity = SwingController.INSTANCE.velocity().scale(0.5);
        looseTicks = 14;
    }

    public float roll(float pt) { return (float) roll.get(pt); }
    public double fov(float pt) { return fov.get(pt); }
    public float pitch(float pt) { return (float) pitch.get(pt); }
    public double dip(float pt) { return dip.get(pt); }
    public double weight(float pt) { return Mth.clamp(weight.get(pt), 0, 1); }
    public Vec3 bodyUp(float pt) { return previousBodyUp.lerp(bodyUp, pt).normalize(); }

    /** Cámara en tercera persona: se aleja, se queda atrás con la inercia y no atraviesa paredes. */
    public Vec3 thirdPerson(LocalPlayer p, Vec3 camera, float pt) {
        double extra = distance.get(pt);
        Vec3 lag = new Vec3(lagX.get(pt), lagY.get(pt), lagZ.get(pt));
        if (extra < 0.01 && lag.lengthSqr() < 0.0001) return camera;
        Vec3 pivot = p.getEyePosition(pt);
        Vec3 offset = camera.subtract(pivot);
        Vec3 wanted = pivot.add(offset.scale(1 + extra / 4.0)).add(lag).add(0, 0.3 * weight(pt), 0);
        BlockHitResult hit = p.level().clip(new ClipContext(pivot, wanted,
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.MISS) {
            Vec3 back = pivot.subtract(hit.getLocation());
            wanted = hit.getLocation().add(back.normalize().scale(Math.min(0.3, back.length())));
        }
        return wanted;
    }

    public void reset() {
        roll.reset();
        fov.reset();
        distance.reset();
        lagX.reset();
        lagY.reset();
        lagZ.reset();
        dip.reset();
        pitch.reset();
        weight.reset();
        bodyUp = previousBodyUp = UP;
        previousVelocity = Vec3.ZERO;
        looseTicks = 0;
        speed = 0;
    }
}
