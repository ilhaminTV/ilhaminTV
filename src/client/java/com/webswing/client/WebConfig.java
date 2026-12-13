package com.webswing.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** config/webswing.properties. Valores 0 = desactivado, 1 = normal. */
public final class WebConfig {
    public static double cameraRoll = 1.0;
    public static double cameraFov = 1.0;
    public static double cameraMotion = 1.0;
    public static double autoTurn = 1.0;
    public static double speedLines = 1.0;
    public static double bodyTilt = 1.0;

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("webswing.properties");
        Properties p = new Properties();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                p.load(reader);
            } catch (IOException ignored) {
            }
        }
        cameraRoll = read(p, "cameraRoll", cameraRoll);
        cameraFov = read(p, "cameraFov", cameraFov);
        cameraMotion = read(p, "cameraMotion", cameraMotion);
        autoTurn = read(p, "autoTurn", autoTurn);
        speedLines = read(p, "speedLines", speedLines);
        bodyTilt = read(p, "bodyTilt", bodyTilt);
        try (Writer writer = Files.newBufferedWriter(file)) {
            p.store(writer, "Web Swing - 0 desactiva, 1 es normal, 2 es el maximo");
        } catch (IOException ignored) {
        }
    }

    private static double read(Properties p, String key, double fallback) {
        double value = fallback;
        try {
            value = Double.parseDouble(p.getProperty(key, String.valueOf(fallback)));
        } catch (NumberFormatException ignored) {
        }
        value = Math.max(0, Math.min(2, value));
        p.setProperty(key, String.valueOf(value));
        return value;
    }
}
