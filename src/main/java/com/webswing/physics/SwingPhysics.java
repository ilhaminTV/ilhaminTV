package com.webswing.physics;

/**
 * Físicas del columpiado. Unidades: bloques y ticks (20 ticks = 1 s).
 *
 * El jugador es un péndulo: la gravedad lo acelera, la telaraña solo puede TIRAR (nunca empujar)
 * y la resistencia del aire crece con el cuadrado de la velocidad. Toda la velocidad sale de
 * convertir altura en movimiento, de recoger telaraña (conservación del momento angular) y de
 * impulsarse en el punto bajo del arco.
 */
public final class SwingPhysics {
    private SwingPhysics() {}

    public static final double GRAVITY = 0.062;
    public static final double SWING_DRAG = 0.0016;
    public static final double AIR_DRAG = 0.0045;
    public static final double DIVE_DRAG = 0.0028;
    public static final double BRAKE_DRAG = 0.014;
    public static final double MAX_SPEED = 3.0;       // 60 bloques/s
    public static final double MIN_ROPE = 6.0;
    public static final double REEL_SPEED = 0.30;
    public static final double CLEARANCE_REEL = 0.65;
    public static final double PUMP = 0.014;
    public static final double PUMP_LIMIT = 1.75;    // impulsarse no te lleva más allá de ~35 bloques/s
    public static final double ZIP_SPEED = 2.4;
    private static final int SUBSTEPS = 6;
    private static final double CATCH = 0.45;         // elasticidad de la telaraña
    private static final double REDIRECT = 0.70;      // parte del tirón que se convierte en arco

    /** Entrada del jugador en un tick. forward y strafe valen -1, 0 o 1 (strafe +1 = derecha). */
    public record Controls(int forward, int strafe, boolean reel, V3 look) {
        public static final Controls NONE = new Controls(0, 0, false, new V3(0, 0, 1));
    }

    public static final class Result {
        public V3 position;
        public V3 velocity;
        public double ropeLength;
        /** Tensión de la cuerda en "veces la gravedad" (0 = floja). La cámara la usa. */
        public double tension;
        public boolean taut;
    }

    /**
     * @param pos        punto del cuerpo del que tira la telaraña (el pecho)
     * @param safeLength longitud máxima para no estrellarse contra el suelo en el punto bajo
     */
    public static Result swing(V3 pos, V3 vel, V3 anchor, double ropeLength, double safeLength, Controls in) {
        double length = ropeLength;

        // Recoger telaraña: automático para librar el suelo, manual al agacharse.
        if (length > safeLength) length = Math.max(Math.max(safeLength, MIN_ROPE), length - CLEARANCE_REEL);
        if (in.reel() && length > MIN_ROPE) {
            double shorter = Math.max(MIN_ROPE, length - REEL_SPEED);
            V3 radial = pos.sub(anchor);
            if (radial.length() >= length - 0.3) {
                V3 n = radial.normalize();
                V3 radialVel = n.mul(vel.dot(n));
                V3 tangential = vel.sub(radialVel);
                // Momento angular: al acortar el radio, la velocidad tangencial aumenta.
                double gain = vel.length() < PUMP_LIMIT ? Math.min(length / shorter, 1.04) : 1.0;
                vel = radialVel.add(tangential.mul(gain));
            }
            length = shorter;
        }

        vel = steer(vel, in, 0.022);

        V3 p = pos;
        V3 v = vel;
        double h = 1.0 / SUBSTEPS;
        double pulled = 0;
        boolean taut = false;

        for (int i = 0; i < SUBSTEPS; i++) {
            V3 a = new V3(0, -GRAVITY, 0).sub(v.mul(v.length() * SWING_DRAG));

            V3 fromAnchor = p.sub(anchor);
            double dist = fromAnchor.length();
            V3 n = fromAnchor.normalize();
            double below = Math.max(0, -n.y()); // 1 = justo debajo del anclaje

            if (in.forward() > 0) {
                V3 tangent = v.sub(n.mul(v.dot(n)));
                if (tangent.length() > 0.2) {
                    // Impulsarse solo rinde cerca del punto bajo, como en un columpio real.
                    double room = Math.max(0, 1 - v.length() / PUMP_LIMIT);
                    a = a.add(tangent.normalize().mul(PUMP * below * below * room));
                } else {
                    a = a.add(in.look().horizontal().normalize().mul(PUMP));
                }
            } else if (in.forward() < 0) {
                a = a.sub(v.mul(0.03));
            }

            v = v.add(a.mul(h));
            p = p.add(v.mul(h));

            V3 r = p.sub(anchor);
            double d = r.length();
            if (d >= length - 1.0e-6) {
                taut = true;
                V3 out = r.normalize();
                double outward = v.dot(out);
                if (outward > 0) {
                    double before = v.length();
                    V3 tangent = v.sub(out.mul(outward));
                    double removed = outward * CATCH;
                    V3 next = tangent.add(out.mul(outward - removed));
                    double lost = before - next.length();
                    if (tangent.length() > 0.25 && lost > 0) {
                        next = next.add(tangent.normalize().mul(lost * REDIRECT));
                    }
                    pulled += removed;
                    v = next;
                }
                // La telaraña es elástica: corrige el estiramiento de forma suave.
                double stretch = d - length;
                if (stretch > 0) p = p.sub(out.mul(Math.min(stretch * 0.35, 0.25)));
            }
        }

        v = v.clampLength(MAX_SPEED);
        Result res = new Result();
        res.position = p;
        res.velocity = v;
        res.ropeLength = length;
        res.taut = taut;
        res.tension = taut ? pulled / GRAVITY : 0;
        return res;
    }

    /** Vuelo libre tras soltar: conserva la inercia (a diferencia del Minecraft normal). */
    public static V3 fly(V3 vel, Controls in) {
        double drag = in.forward() > 0 ? DIVE_DRAG : in.forward() < 0 ? BRAKE_DRAG : AIR_DRAG;
        V3 v = steer(vel, in, 0.018);
        v = v.add(new V3(0, -GRAVITY, 0)).sub(v.mul(v.length() * drag));
        if (v.horizontalLength() < 0.25 && in.forward() > 0) {
            v = v.add(in.look().horizontal().normalize().mul(0.015));
        }
        return v.clampLength(MAX_SPEED);
    }

    /** Gira la inercia horizontal hacia donde se mira, sin regalar velocidad. */
    private static V3 steer(V3 vel, Controls in, double rate) {
        double speed = vel.horizontalLength();
        V3 look = in.look().horizontal().normalize();
        if (speed < 0.2 || look.length() < 0.5) return vel;
        V3 heading = vel.horizontal().normalize();
        V3 wanted = look.rotateY(in.strafe() * Math.toRadians(55));
        double cross = heading.x() * wanted.z() - heading.z() * wanted.x();
        double dot = heading.x() * wanted.x() + heading.z() * wanted.z();
        double angle = Math.atan2(cross, dot);
        if (Math.abs(angle) > Math.toRadians(125)) return vel; // mirar atrás no invierte el vuelo
        double max = in.strafe() != 0 ? rate * 1.4 : rate * 0.7;
        double turn = Math.max(-max, Math.min(max, angle));
        V3 turned = heading.rotateY(turn).mul(speed);
        return new V3(turned.x(), vel.y(), turned.z());
    }

    /** Impulso al soltar saltando: más fuerte cuanto más rápido vas. */
    public static V3 releaseBoost(V3 vel, V3 look) {
        V3 dir = vel.horizontalLength() > 0.2 ? vel.horizontal().normalize() : look.horizontal().normalize();
        double speed = vel.length();
        V3 v = vel.add(dir.mul(0.18 + Math.min(speed, 2.0) * 0.10));
        return new V3(v.x(), Math.max(v.y(), 0) + 0.55, v.z()).clampLength(MAX_SPEED);
    }

    /** Soltar mientras se sube da un pequeño latigazo. */
    public static V3 release(V3 vel) {
        return vel.y() > 0.15 ? vel.mul(1.06).clampLength(MAX_SPEED) : vel;
    }

    /** Impulso inicial al enganchar la telaraña desde el suelo. */
    public static V3 groundLaunch(V3 vel, V3 pos, V3 anchor) {
        V3 toward = anchor.sub(pos).horizontal().normalize();
        V3 v = vel.add(toward.mul(0.35));
        return new V3(v.x(), Math.max(v.y(), 0.85), v.z());
    }

    /** Tirón directo hacia un punto. */
    public static V3 zip(V3 pos, V3 vel, V3 target) {
        V3 to = target.sub(pos);
        double dist = to.length();
        double speed = Math.min(ZIP_SPEED, 0.5 + dist * 0.22);
        return vel.lerp(to.normalize().mul(speed), 0.28);
    }
}
