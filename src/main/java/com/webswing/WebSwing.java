package com.webswing;

import com.webswing.item.WebShooterItem;
import com.webswing.net.WebStatePayload;
import com.webswing.net.WebSyncPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class WebSwing implements ModInitializer {
    public static final String MOD_ID = "webswing";

    public static final Item WEB_SHOOTER = new WebShooterItem(new Item.Properties().stacksTo(1));

    /** Jugadores que tienen una telaraña activa ahora mismo (lado servidor). */
    private static final Set<UUID> SWINGING = new HashSet<>();

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.ITEM, id("web_shooter"), WEB_SHOOTER);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(WEB_SHOOTER));

        PayloadTypeRegistry.playC2S().register(WebStatePayload.TYPE, WebStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(WebSyncPayload.TYPE, WebSyncPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(WebStatePayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            boolean active = payload.active() && hasShooter(player)
                    && payload.anchor().distanceToSqr(player.position()) < 140 * 140;
            if (active) SWINGING.add(player.getUUID());
            else SWINGING.remove(player.getUUID());
            WebSyncPayload sync = new WebSyncPayload(player.getId(), active,
                    active ? payload.anchor() : Vec3.ZERO, payload.leftHand());
            for (ServerPlayer other : PlayerLookup.tracking(player)) {
                if (other != player && ServerPlayNetworking.canSend(other, WebSyncPayload.TYPE)) {
                    ServerPlayNetworking.send(other, sync);
                }
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                SWINGING.remove(handler.player.getUUID()));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (SWINGING.contains(player.getUUID())) player.resetFallDistance();
            }
        });

        // Con los lanzadores en la mano se aterriza como un superhéroe: sin daño por caída.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(
                entity instanceof ServerPlayer player
                        && source.is(DamageTypeTags.IS_FALL)
                        && hasShooter(player)));
    }

    public static boolean hasShooter(net.minecraft.world.entity.player.Player player) {
        return player.getMainHandItem().is(WEB_SHOOTER) || player.getOffhandItem().is(WEB_SHOOTER);
    }
}
