package vasya.visuals;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

final class Config {
    static final String[] THEME_NAMES = {"неон", "закат", "лёд", "токсик", "сакура"};
    private static final int[][] THEMES = {
            {0x00E5FF, 0xB04CFF}, {0xFF8A00, 0xFF2D75}, {0xE0F7FF, 0x3A8DFF},
            {0xB6FF00, 0x00C97B}, {0xFFC1E3, 0xFF5CA8}};

    static final String[] NAMES = {"Водяной знак", "Инфо", "Список функций", "Клавиши",
            "Панель цели", "Хитмаркер", "Волна прыжка", "Взрыв удара", "Шлейф",
            "Подсветка цели", "Китайская шляпа", "Частицы в мире"};
    static final int WATERMARK = 0, INFO = 1, LIST = 2, KEYS = 3, TARGET = 4,
            HITMARKER = 5, JUMP = 6, BURST = 7, TRAIL = 8,
            ESP = 9, HAT = 10, AMBIENT = 11;

    static final boolean[] enabled = new boolean[NAMES.length];
    static int theme = 0;

    static {
        java.util.Arrays.fill(enabled, true);
        enabled[LIST] = false;
        enabled[TRAIL] = false;
    }

    /** Цвет темы (без альфы), плавно переливается; offset сдвигает фазу. */
    static int color(float offset) {
        float t = (System.currentTimeMillis() % 3000) / 3000f + offset;
        float k = (float) (Math.sin(t * Math.PI * 2) + 1) / 2;
        int a = THEMES[theme][0], b = THEMES[theme][1];
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            result |= (int) (from + (to - from) * k) << shift;
        }
        return result;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("vasyavisuals.properties");
    }

    static void load() {
        if (!Files.exists(file())) return;
        try (var in = Files.newInputStream(file())) {
            var p = new Properties();
            p.load(in);
            for (int i = 0; i < enabled.length; i++) {
                enabled[i] = Boolean.parseBoolean(p.getProperty("f" + i, String.valueOf(enabled[i])));
            }
            theme = Math.floorMod(Integer.parseInt(p.getProperty("theme", "0")), THEMES.length);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("VasyaVisuals: не удалось прочитать настройки: " + e);
        }
    }

    static void save() {
        var p = new Properties();
        for (int i = 0; i < enabled.length; i++) p.setProperty("f" + i, String.valueOf(enabled[i]));
        p.setProperty("theme", String.valueOf(theme));
        try (var out = Files.newOutputStream(file())) {
            p.store(out, "VasyaVisuals");
        } catch (IOException e) {
            System.err.println("VasyaVisuals: не удалось сохранить настройки: " + e);
        }
    }
}
