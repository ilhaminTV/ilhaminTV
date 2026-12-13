package com.webswing.client;

import com.webswing.WebSwing;
import com.webswing.net.WebStatePayload;
import com.webswing.physics.SwingPhysics;
import com.webswing.physics.V3;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Máquina de estados del movimiento del jugador local. */
public final class SwingController {
    public static final SwingController INSTANCE = new SwingController();

    public enum State { NONE, SHOOTING, SWINGING, ZIPPING, FLYING }

    private static final double CHEST = 1.0;
    private static final double RANGE = 80;

    public State state = State.NONE;
    /** Punto donde está pegada la telaraña (válido en SHOOTING, SWINGING y ZIPPING). */
    public Vec3 anchor = Vec3.ZERO;
    private BlockPos anchorBlock = BlockPos.ZERO;
    private boolean zipWanted;
    public boolean leftArm;
    public double ropeLength;
    public double tension;
    public boolean taut;
    public int shotTicks;
    public int shotDuration = 1;
    private V3 velocity = V3.ZERO;
    private Vec3 lastPos = Vec3.ZERO;
    private boolean useLatched;
    private boolean jumpWasDown;
    private int zipTicks;
    private int airTicks;
    private boolean nextLeft;

    public Vec3 velocity() { return Vecs.mc(velocity); }

    public boolean hasWeb() {
        return state == State.SHOOTING || state == State.SWINGING || state == State.ZIPPING;
    }

    // ------------------------------------------------------------------ disparo

    public void onUse(LocalPlayer player, InteractionHand hand) {
        if (useLatched) return;
        useLatched = true;
        if (player.input.shiftKeyDown) zip(player);
        else shoot(player, hand, false);
    }

    public void zipFromKey(LocalPlayer player) {
        if (WebSwing.hasShooter(player)) zip(player);
    }

    private void zip(LocalPlayer player) {
        InteractionHand hand = player.getMainHandItem().is(WebSwing.WEB_SHOOTER)
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        shoot(player, hand, true);
    }

    private boolean canUsePowers(LocalPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.getAbilities().flying && !p.isPassenger()
                && !p.isFallFlying() && !p.isInWater() && !p.isInLava() && !p.onClimbable() && !p.isSleeping();
    }

    private void shoot(LocalPlayer player, InteractionHand hand, boolean zip) {
        if (!canUsePowers(player)) return;
        boolean left = nextLeft;
        BlockHitResult hit = zip ? lookHit(player, RANGE) : findAnchor(player, left);
        if (hit == null) {
            player.playSound(SoundEvents.DISPENSER_FAIL, 0.5f, 1.6f);
            return;
        }
        // Si ya colgabas de otra telaraña, primero se suelta.
        if (state == State.SWINGING || state == State.ZIPPING) {
            CinematicCamera.INSTANCE.letGo(anchor, player);
            send(false);
        }
        jumpWasDown = player.input.jumping;
        nextLeft = !nextLeft;
        leftArm = left;
        zipWanted = zip;
        anchor = hit.getLocation();
        anchorBlock = hit.getBlockPos();
        double distance = player.getEyePosition().distanceTo(anchor);
        shotDuration = Math.max(1, Math.min(5, (int) Math.ceil(distance / 14.0)));
        shotTicks = 0;
        // La velocidad actual se conserva mientras la telaraña viaja hasta el bloque.
        if (state == State.NONE) {
            velocity = Vecs.v(player.getDeltaMovement());
            airTicks = 0;
        }
        lastPos = player.position();
        state = State.SHOOTING;
        player.swing(hand);
        player.playSound(SoundEvents.FISHING_BOBBER_THROW, 0.9f, 1.7f);
        CinematicCamera.INSTANCE.kick(3.0, 0);
    }

    private BlockHitResult ray(LocalPlayer p, Vec3 from, Vec3 to) {
        BlockHitResult hit = p.level().clip(new ClipContext(from, to,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private BlockHitResult lookHit(LocalPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        return ray(p, eye, eye.add(p.getLookAngle().scale(range)));
    }

    /**
     * Primero respeta a dónde apuntas. Si apuntas al cielo o muy bajo, busca un punto real
     * delante y arriba, alternando el lado como hace Spider-Man con cada mano.
     * Sin bloques no hay telaraña.
     */
    private BlockHitResult findAnchor(LocalPlayer p, boolean left) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult aimed = lookHit(p, RANGE);
        if (aimed != null && aimed.getLocation().y > eye.y + 5) return aimed;

        Vec3 look = p.getLookAngle();
        Vec3 heading = new Vec3(look.x, 0, look.z).normalize();
        Vec3 motion = p.getDeltaMovement().multiply(1, 0, 1);
        if (motion.length() > 0.4) heading = heading.scale(0.65).add(motion.normalize().scale(0.35)).normalize();
        V3 forward = Vecs.v(heading);
        double side = left ? -1 : 1;

        BlockHitResult best = null;
        double bestScore = -1.0e9;
        int[] pitches = {25, 35, 45, 55, 65, 75};
        int[] yaws = {0, 12, -12, 28, -28, 45, -45, 65, -65, 85, -85};
        for (int pitch : pitches) {
            double up = Math.sin(Math.toRadians(pitch));
            double flat = Math.cos(Math.toRadians(pitch));
            for (int yaw : yaws) {
                V3 dir = forward.rotateY(Math.toRadians(yaw)).mul(flat).withY(up);
                BlockHitResult hit = ray(p, eye, eye.add(Vecs.mc(dir).scale(RANGE)));
                if (hit == null) continue;
                double height = hit.getLocation().y - eye.y;
                double dist = hit.getLocation().distanceTo(eye);
                if (height < 6 || dist < 9) continue;
                double score = -Math.abs(dist - 30) * 0.035 - Math.abs(pitch - 48) * 0.012
                        - Math.abs(yaw) * 0.009 + (yaw * side > 0 ? 0.25 : 0) + Math.min(height, 30) * 0.02;
                if (score > bestScore) {
                    bestScore = score;
                    best = hit;
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ movimiento

    /** Sustituye al movimiento normal. Devuelve false para dejar actuar a Minecraft. */
    public boolean travel(LocalPlayer p) {
        if (state == State.NONE) return false;
        if (!canUsePowers(p) || p.position().distanceToSqr(lastPos) > 100) { // teletransporte, agua, etc.
            stop(p);
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean jumpDown = p.input.jumping;
        boolean jumpPressed = jumpDown && !jumpWasDown;
        jumpWasDown = jumpDown;

        int forward = (p.input.up ? 1 : 0) - (p.input.down ? 1 : 0);
        int strafe = (p.input.right ? 1 : 0) - (p.input.left ? 1 : 0);
        SwingPhysics.Controls controls = new SwingPhysics.Controls(forward, strafe,
                p.input.shiftKeyDown && state == State.SWINGING, Vecs.v(p.getLookAngle()));

        if (hasWeb()) {
            boolean holding = mc.options.keyUse.isDown() || (state != State.SWINGING && zipWanted);
            if (!WebSwing.hasShooter(p) || p.level().getBlockState(anchorBlock).isAir()) {
                release(p);
            } else if (jumpPressed && state != State.SHOOTING && !p.onGround()) {
                velocity = SwingPhysics.releaseBoost(velocity, Vecs.v(p.getLookAngle()));
                release(p);
                p.playSound(SoundEvents.PHANTOM_FLAP, 0.5f, 1.4f);
                CinematicCamera.INSTANCE.kick(7.0, -0.05);
            } else if (!holding) {
                velocity = SwingPhysics.release(velocity);
                release(p);
            }
        }

        if (jumpPressed && state == State.SWINGING && p.onGround()) {
            velocity = velocity.withY(0.6);
        }
        CinematicCamera.INSTANCE.autoTurn(p, Vecs.mc(velocity));

        V3 chest = Vecs.v(p.position()).add(new V3(0, CHEST, 0));
        V3 target;
        tension = 0;
        taut = false;

        switch (state) {
            case SHOOTING -> {
                target = chest.add(coast(p, controls));
                if (++shotTicks >= shotDuration) attach(p, chest);
            }
            case SWINGING -> {
                SwingPhysics.Result r = SwingPhysics.swing(chest, velocity, Vecs.v(anchor), ropeLength,
                        safeLength(p), controls);
                velocity = r.velocity;
                ropeLength = r.ropeLength;
                tension = r.tension;
                taut = r.taut;
                target = r.position;
                // Si superas el anclaje la telaraña ya no puede sostenerte.
                if (target.y() > anchor.y - 1.0) release(p);
            }
            case ZIPPING -> {
                velocity = SwingPhysics.zip(chest, velocity, Vecs.v(anchor));
                taut = true;
                tension = 1.5;
                target = chest.add(velocity);
                double remaining = Vecs.v(anchor).sub(chest).length();
                if (remaining < 2.6 || ++zipTicks > 50 || (zipTicks > 3 && p.horizontalCollision)) {
                    velocity = velocity.mul(0.2).withY(0.62);
                    target = chest.add(velocity);
                    release(p);
                    CinematicCamera.INSTANCE.kick(-2.0, 0.08);
                }
            }
            default -> {
                velocity = p.onGround() ? velocity : SwingPhysics.fly(velocity, controls);
                target = chest.add(velocity);
            }
        }

        move(p, target.sub(chest));
        return true;
    }

    /** Inercia mientras la telaraña todavía no ha llegado. */
    private V3 coast(LocalPlayer p, SwingPhysics.Controls controls) {
        if (p.onGround()) {
            velocity = velocity.mul(0.85).withY(-0.08);
        } else {
            velocity = SwingPhysics.fly(velocity, controls);
        }
        return velocity;
    }

    private void attach(LocalPlayer p, V3 chest) {
        V3 a = Vecs.v(anchor);
        if (zipWanted) {
            state = State.ZIPPING;
            zipTicks = 0;
        } else {
            state = State.SWINGING;
            ropeLength = Math.max(SwingPhysics.MIN_ROPE, a.sub(chest).length());
            if (p.onGround()) {
                velocity = SwingPhysics.groundLaunch(velocity, chest, a);
                ropeLength *= 0.93;
            }
        }
        p.playSound(SoundEvents.LEASH_KNOT_PLACE, 1.0f, 1.5f);
        send(true);
    }

    private void move(LocalPlayer p, V3 delta) {
        Vec3 wanted = Vecs.mc(delta);
        p.setDeltaMovement(wanted);
        p.move(MoverType.SELF, wanted);
        Vec3 after = p.getDeltaMovement(); // Minecraft pone a cero los ejes que han chocado
        boolean hitX = after.x == 0 && wanted.x != 0;
        boolean hitZ = after.z == 0 && wanted.z != 0;
        boolean hitY = p.verticalCollision;
        double impact = Math.max(0, -velocity.y());
        double wallSpeed = velocity.horizontalLength();
        velocity = new V3(hitX ? 0 : velocity.x(), hitY ? 0 : velocity.y(), hitZ ? 0 : velocity.z());

        // Chocar con una pared mientras te columpias: apoyas los pies y subes.
        if ((hitX || hitZ) && state == State.SWINGING && wallSpeed > 0.5) {
            velocity = velocity.withY(Math.max(velocity.y(), Math.min(0.55, wallSpeed * 0.4)));
            CinematicCamera.INSTANCE.kick(0, 0.06);
        }

        p.setDeltaMovement(Vecs.mc(velocity));
        p.resetFallDistance();
        p.calculateEntityAnimation(false);
        lastPos = p.position();

        airTicks = p.onGround() ? 0 : airTicks + 1;
        if (p.onGround() && airTicks == 0 && state == State.FLYING) {
            CinematicCamera.INSTANCE.kick(0, Math.min(0.45, impact * 0.28));
            stop(p);
        } else if (p.onGround() && state == State.SWINGING) {
            velocity = velocity.mul(0.93); // rozar el suelo con los pies frena
        }
    }

    /** Longitud máxima de telaraña para que los pies no toquen el suelo en el punto bajo. */
    private double safeLength(LocalPlayer p) {
        Vec3 from = p.position().add(0, CHEST, 0);
        Vec3 ahead = from.add(velocity.x() * 8, 0, velocity.z() * 8);
        double ground = -1.0e9;
        for (Vec3 start : new Vec3[]{from, ahead}) {
            BlockHitResult hit = ray(p, start, start.add(0, -64, 0));
            if (hit != null && start.y - hit.getLocation().y > 0.5) ground = Math.max(ground, hit.getLocation().y);
        }
        return Mth.clamp(anchor.y - ground - 3.0, SwingPhysics.MIN_ROPE, 1.0e6);
    }

    private void release(LocalPlayer p) {
        boolean wasAttached = state == State.SWINGING || state == State.ZIPPING;
        if (wasAttached) CinematicCamera.INSTANCE.letGo(anchor, p);
        state = State.FLYING;
        zipWanted = false;
        airTicks = 1;
        if (wasAttached) send(false);
    }

    private void stop(LocalPlayer p) {
        if (state == State.SWINGING || state == State.ZIPPING) send(false);
        state = State.NONE;
        zipWanted = false;
        tension = 0;
        taut = false;
    }

    public void hardReset() {
        state = State.NONE;
        zipWanted = false;
        useLatched = false;
        velocity = V3.ZERO;
    }

    public void endTick(Minecraft mc) {
        if (!mc.options.keyUse.isDown()) useLatched = false;
        if (mc.player == null || !mc.player.isAlive()) {
            state = State.NONE;
            return;
        }
        // Si Minecraft no llama a travel (montura, cama...) no nos quedamos enganchados.
        if (state != State.NONE && (mc.player.isPassenger() || mc.player.isSleeping())) stop(mc.player);
    }

    /** ¿La telaraña sale de la muñeca izquierda del modelo? */
    public boolean usesLeftArm() {
        return leftArm;
    }

    private void send(boolean active) {
        if (ClientPlayNetworking.canSend(WebStatePayload.TYPE)) {
            ClientPlayNetworking.send(new WebStatePayload(active, anchor, leftArm));
        }
    }
}
