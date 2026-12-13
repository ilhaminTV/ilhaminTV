package com.webswing.net;

import com.webswing.WebSwing;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Cliente → servidor: "he enganchado / soltado la telaraña". */
public record WebStatePayload(boolean active, Vec3 anchor, boolean leftHand) implements CustomPacketPayload {
    public static final Type<WebStatePayload> TYPE = new Type<>(WebSwing.id("state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebStatePayload> CODEC = CustomPacketPayload.codec(
            (p, buf) -> {
                buf.writeBoolean(p.active);
                buf.writeDouble(p.anchor.x);
                buf.writeDouble(p.anchor.y);
                buf.writeDouble(p.anchor.z);
                buf.writeBoolean(p.leftHand);
            },
            buf -> new WebStatePayload(buf.readBoolean(),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
