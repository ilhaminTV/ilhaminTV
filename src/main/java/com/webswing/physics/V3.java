package com.webswing.physics;

/** Vector 3D inmutable. Sin dependencias de Minecraft para poder simular las físicas fuera del juego. */
public record V3(double x, double y, double z) {
    public static final V3 ZERO = new V3(0, 0, 0);
    public static final V3 UP = new V3(0, 1, 0);

    public V3 add(V3 o) { return new V3(x + o.x, y + o.y, z + o.z); }
    public V3 sub(V3 o) { return new V3(x - o.x, y - o.y, z - o.z); }
    public V3 mul(double s) { return new V3(x * s, y * s, z * s); }
    public double dot(V3 o) { return x * o.x + y * o.y + z * o.z; }
    public double length() { return Math.sqrt(x * x + y * y + z * z); }
    public double horizontalLength() { return Math.sqrt(x * x + z * z); }
    public V3 normalize() {
        double l = length();
        return l < 1.0e-9 ? ZERO : mul(1.0 / l);
    }
    public V3 horizontal() { return new V3(x, 0, z); }
    public V3 withY(double ny) { return new V3(x, ny, z); }
    public V3 lerp(V3 o, double t) { return add(o.sub(this).mul(t)); }
    public V3 clampLength(double max) {
        double l = length();
        return l > max ? mul(max / l) : this;
    }
    /** Gira alrededor del eje Y. Ángulo positivo = hacia la derecha del jugador (convención de Minecraft). */
    public V3 rotateY(double radians) {
        double c = Math.cos(radians), s = Math.sin(radians);
        return new V3(x * c - z * s, y, x * s + z * c);
    }
}
