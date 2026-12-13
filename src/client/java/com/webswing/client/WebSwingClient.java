package com.webswing.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.webswing.item.WebShooterItem;
import com.webswing.client.render.SpeedLinesHud;
import com.webswing.client.render.WebRenderer;
import com.webswing.net.WebSyncPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import org.lwjgl.glfw.GLFW;

public class WebSwingClient implements ClientModInitializer {
    public static KeyMapping zipKey;

    @Override
    public void onInitializeClient() {
        WebConfig.load();

        zipKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.webswing.zip", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.webswing"));

        WebShooterItem.clientFire = (player, hand) -> {
            if (player instanceof LocalPlayer local) SwingController.INSTANCE.onUse(local, hand);
        };

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.isPaused()) return;
            while (zipKey.consumeClick()) {
                if (client.player != null && client.screen == null) SwingController.INSTANCE.zipFromKey(client.player);
            }
            SwingController.INSTANCE.endTick(client);
            CinematicCamera.INSTANCE.tick(client);
        });

        ClientPlayNetworking.registerGlobalReceiver(WebSyncPayload.TYPE,
                (payload, context) -> RemoteWebs.accept(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            SwingController.INSTANCE.hardReset();
            CinematicCamera.INSTANCE.reset();
            RemoteWebs.clear();
        });

        WorldRenderEvents.AFTER_ENTITIES.register(WebRenderer::render);
        HudRenderCallback.EVENT.register(SpeedLinesHud::render);
    }
}
