package com.webswing.client;

import com.webswing.net.WebSyncPayload;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Telarañas de los demás jugadores. */
public final class RemoteWebs {
    public record Web(Vec3 anchor, boolean leftHand) {}

    public static final Map<Integer, Web> ACTIVE = new HashMap<>();

    public static void accept(WebSyncPayload p) {
        if (p.active()) ACTIVE.put(p.entityId(), new Web(p.anchor(), p.leftHand()));
        else ACTIVE.remove(p.entityId());
    }

    public static void clear() {
        ACTIVE.clear();
    }
}
