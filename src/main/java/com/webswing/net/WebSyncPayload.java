package com.webswing.net;

import com.webswing.WebSwing;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Servidor → otros clientes, para que vean la telaraña y la pose. */
public record WebSyncPayload(int entityId, boolean active, Vec3 anchor, boolean leftHand) implements CustomPacketPayload {
    public static final Type<WebSyncPayload> TYPE = new Type<>(WebSwing.id("sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WebSyncPayload> CODEC = CustomPacketPayload.codec(
            (p, buf) -> {
                buf.writeVarInt(p.entityId);
                buf.writeBoolean(p.active);
                buf.writeDouble(p.anchor.x);
                buf.writeDouble(p.anchor.y);
                buf.writeDouble(p.anchor.z);
                buf.writeBoolean(p.leftHand);
            },
            buf -> new WebSyncPayload(buf.readVarInt(), buf.readBoolean(),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
