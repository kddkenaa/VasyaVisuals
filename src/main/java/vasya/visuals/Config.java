package vasya.visuals;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

final class Config {
    static final String[] MENU_STYLES = {"обычное", "колонка", "плитки", "окна"};
    static final String[] THEME_NAMES = {"неон", "закат", "лёд", "токсик", "сакура", "своя"};
    private static final int[][] THEMES = {
            {0x00E5FF, 0xB04CFF}, {0xFF8A00, 0xFF2D75}, {0xE0F7FF, 0x3A8DFF},
            {0xB6FF00, 0x00C97B}, {0xFFC1E3, 0xFF5CA8}};

    static final String[] NAMES = {"Водяной знак", "Инфо", "Список функций", "Клавиши",
            "Панель цели", "Хитмаркер", "Волна прыжка", "Взрыв удара", "Шлейф",
            "Подсветка цели", "Китайская шляпа", "Частицы в мире",
            "Эффекты зелий", "Компас", "CPS", "Прицел", "Эффект убийства", "Подсветка блока",
            "Небо", "Туман", "Время и погода", "Броня", "Мало здоровья", "Чанки", "Перезарядка", "Откат предметов"};
    static final int WATERMARK = 0, INFO = 1, LIST = 2, KEYS = 3, TARGET = 4,
            HITMARKER = 5, JUMP = 6, BURST = 7, TRAIL = 8,
            ESP = 9, HAT = 10, AMBIENT = 11,
            EFFECTS = 12, COMPASS = 13, CPS = 14, CROSSHAIR = 15, KILL = 16, BLOCK = 17,
            SKY = 18, FOG = 19, TIME = 20, ARMOR = 21, LOWHP = 22, CHUNKS = 23, COOLDOWN = 24, COOLITEMS = 25;

    /** Элементы HUD, которые можно двигать и масштабировать. */
    static final int[] HUD_IDS = {WATERMARK, INFO, LIST, KEYS, TARGET, EFFECTS, COMPASS, CPS, ARMOR, COOLDOWN, COOLITEMS};
    static String myPreset = "";
    static boolean panelRight;

    /** Позиции элементов HUD в долях свободного места на экране (0..1). */
    static final float[] posX = new float[NAMES.length];
    static final float[] posY = new float[NAMES.length];

    static void resetPositions() {
        place(WATERMARK, 0.01f, 0.01f);
        place(INFO, 0.01f, 0.98f);
        place(LIST, 0.99f, 0.01f);
        place(KEYS, 0.99f, 0.97f);
        place(TARGET, 0.62f, 0.58f);
        place(EFFECTS, 0.01f, 0.4f);
        place(COMPASS, 0.5f, 0.01f);
        place(CPS, 0.01f, 0.12f);
        place(ARMOR, 0.65f, 0.93f);
        place(COOLDOWN, 0.5f, 0.6f);
        place(COOLITEMS, 0.99f, 0.42f);
    }

    private static void place(int id, float x, float y) {
        posX[id] = x;
        posY[id] = y;
    }

    static final boolean[] enabled = new boolean[NAMES.length];
    static int theme = 0;

    static {
        java.util.Arrays.fill(enabled, true);
        enabled[LIST] = false;
        enabled[TRAIL] = false;
        enabled[SKY] = enabled[FOG] = enabled[TIME] = false;
        resetPositions();
    }

    /** Цвет темы (без альфы), плавно переливается; offset сдвигает фазу. */
    static int color(float offset) {
        float t = (System.currentTimeMillis() % 3000000) / 3000f * S.f("ui.speed") + offset;
        float k = (float) (Math.sin(t * Math.PI * 2) + 1) / 2;
        boolean own = theme == THEMES.length;
        int a = own ? S.i("c1.r") << 16 | S.i("c1.g") << 8 | S.i("c1.b") : THEMES[theme][0];
        int b = own ? S.i("c2.r") << 16 | S.i("c2.g") << 8 | S.i("c2.b") : THEMES[theme][1];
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
            for (int i = 0; i < posX.length; i++) {
                posX[i] = Float.parseFloat(p.getProperty("x" + i, String.valueOf(posX[i])));
                posY[i] = Float.parseFloat(p.getProperty("y" + i, String.valueOf(posY[i])));
            }
            theme = Math.floorMod(Integer.parseInt(p.getProperty("theme", "0")), THEME_NAMES.length);
            for (var o : S.ALL.values()) {
                S.set(o.key, Float.parseFloat(p.getProperty("o." + o.key, String.valueOf(o.value))));
            }
            // тема раньше хранилась отдельно
            if (!p.containsKey("o.ui.theme")) S.set("ui.theme", theme);
            theme = S.i("ui.theme");
            // этих функций больше нет
            enabled[HAT] = enabled[AMBIENT] = false;
            myPreset = p.getProperty("preset", "");
            panelRight = Boolean.parseBoolean(p.getProperty("panelRight"));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("VasyaVisuals: не удалось прочитать настройки: " + e);
        }
    }

    static void save() {
        var p = new Properties();
        for (int i = 0; i < enabled.length; i++) p.setProperty("f" + i, String.valueOf(enabled[i]));
        for (int i = 0; i < posX.length; i++) {
            p.setProperty("x" + i, String.valueOf(posX[i]));
            p.setProperty("y" + i, String.valueOf(posY[i]));
        }
        p.setProperty("theme", String.valueOf(theme));
        for (var o : S.ALL.values()) p.setProperty("o." + o.key, String.valueOf(o.value));
        p.setProperty("preset", myPreset);
        p.setProperty("panelRight", String.valueOf(panelRight));
        try (var out = Files.newOutputStream(file())) {
            p.store(out, "VasyaVisuals");
        } catch (IOException e) {
            System.err.println("VasyaVisuals: не удалось сохранить настройки: " + e);
        }
    }
}
