package com.webswing.client.render;

import com.mojang.math.Axis;
import com.webswing.client.CinematicCamera;
import com.webswing.client.WebConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.util.Random;

/** Líneas de velocidad sutiles en los bordes de la pantalla. */
public final class SpeedLinesHud {
    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        double speed = CinematicCamera.INSTANCE.speed;
        double strength = Mth.clamp((speed - 1.1) / 1.4, 0, 1) * WebConfig.speedLines;
        if (strength <= 0.01) return;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        double radius = Math.hypot(width, height) / 2.0;
        Random random = new Random(System.currentTimeMillis() / 70);
        int alpha = (int) Mth.clamp(strength * 70, 0, 110);
        int color = (alpha << 24) | 0xFFFFFF;
        for (int i = 0; i < 26; i++) {
            float angle = random.nextFloat() * 360f;
            int start = (int) (radius * (0.62 + random.nextDouble() * 0.25));
            int length = (int) (radius * (0.08 + random.nextDouble() * 0.2) * Math.min(1.5, strength + 0.4));
            graphics.pose().pushPose();
            graphics.pose().translate(width / 2.0, height / 2.0, 0);
            graphics.pose().mulPose(Axis.ZP.rotationDegrees(angle));
            graphics.fill(start, 0, start + length, 1, color);
            graphics.pose().popPose();
        }
    }
}
