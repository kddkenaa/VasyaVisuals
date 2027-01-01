package vasya.visuals;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

final class Config {
    static final int[] COLORS = {0x55FFFF, 0xFF55FF, 0x55FF55, 0xFFAA00, 0xFF5555};
    static final String[] COLOR_NAMES = {"голубой", "розовый", "зелёный", "оранжевый", "красный"};

    static boolean hud = true;
    static boolean target = true;
    static boolean jumpCircle = true;
    static boolean hitParticles = true;
    static int color = 0;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("vasyavisuals.properties");
    }

    static void load() {
        if (!Files.exists(file())) return;
        try (var in = Files.newInputStream(file())) {
            var p = new Properties();
            p.load(in);
            hud = Boolean.parseBoolean(p.getProperty("hud", "true"));
            target = Boolean.parseBoolean(p.getProperty("target", "true"));
            jumpCircle = Boolean.parseBoolean(p.getProperty("jumpCircle", "true"));
            hitParticles = Boolean.parseBoolean(p.getProperty("hitParticles", "true"));
            color = Math.floorMod(Integer.parseInt(p.getProperty("color", "0")), COLORS.length);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("VasyaVisuals: не удалось прочитать настройки: " + e);
        }
    }

    static void save() {
        var p = new Properties();
        p.setProperty("hud", String.valueOf(hud));
        p.setProperty("target", String.valueOf(target));
        p.setProperty("jumpCircle", String.valueOf(jumpCircle));
        p.setProperty("hitParticles", String.valueOf(hitParticles));
        p.setProperty("color", String.valueOf(color));
        try (var out = Files.newOutputStream(file())) {
            p.store(out, "VasyaVisuals");
        } catch (IOException e) {
            System.err.println("VasyaVisuals: не удалось сохранить настройки: " + e);
        }
    }
}
