package com.webswing.client;

import com.webswing.physics.V3;
import net.minecraft.world.phys.Vec3;

public final class Vecs {
    public static V3 v(Vec3 a) { return new V3(a.x, a.y, a.z); }
    public static Vec3 mc(V3 a) { return new Vec3(a.x(), a.y(), a.z()); }
}
