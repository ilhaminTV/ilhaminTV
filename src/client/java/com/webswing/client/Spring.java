package com.webswing.client;

/** Valor suavizado con muelle: la cámara tiene peso, no salta de golpe. */
public final class Spring {
    private final double stiffness;
    private final double damping;
    private double value;
    private double previous;
    private double speed;

    public Spring(double stiffness, double damping) {
        this.stiffness = stiffness;
        this.damping = damping;
    }

    public void tick(double target) {
        previous = value;
        speed += (target - value) * stiffness;
        speed *= 1 - damping;
        value += speed;
    }

    public void push(double impulse) { speed += impulse; }

    public double get(float partialTick) { return previous + (value - previous) * partialTick; }

    public double current() { return value; }

    public void reset() { value = previous = speed = 0; }
}
