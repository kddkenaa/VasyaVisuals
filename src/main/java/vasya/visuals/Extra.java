package vasya.visuals;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class Extra {
    private static S.Module find(int feature) {
        for (S.Module m : S.MODULES) if (m.feature == feature) return m;
        return null;
    }
    private static void into(int feature, String title) { S.module = find(feature); S.group(title, true); }
    static void setup() {
        Config.enabled[Config.FOG] = false;

        into(Config.CROSSHAIR, "Режим и конструктор");
        S.pick("ch.mode", "Режим", 1, "статичный", "динамичный");
        S.num("ch.rays", "Свой: лучи", 3, 1, 12, 1);
        S.num("ch.angle", "Свой: поворот", 0, 0, 355, 5);
        S.flag("ch.dot", "Свой: точка", true);
        S.flag("ch.ring", "Свой: кольцо", false);

        into(Config.HITMARKER, "Стиль");
        S.pick("mark.style", "Форма", 0, "крестик", "плюс", "уголки", "круг", "ромб", "точки", "звезда", "взрыв");
        S.num("mark.thick", "Толщина", 1, 0.25f, 4, 0.25f);
        S.flag("mark.pop", "Анимация разлёта", true);
        S.color("mark", 0);

        into(Config.SKY, "Даль и пресеты");
        S.num("sky.haze", "Светлота дали", 0.25f, 0, 1, 0.05f);
        preset("Закат", 255, 110, 80);
        preset("Розовое", 235, 70, 240);
        preset("Ночь", 20, 20, 60);
        preset("Мята", 90, 220, 180);
        preset("Кровавое", 140, 15, 30);
        preset("Космос", 70, 30, 130);
    }

    private static void preset(String name, int r, int g, int b) {
        S.Opt o = S.button(name, () -> { S.set("sky.style", 0); S.set("sky.mode", 2); S.set("sky.r", r); S.set("sky.g", g); S.set("sky.b", b); Config.save(); });
        o.half = true;
    }

    static int horizon() {
        if (S.i("sky.style") > 0) return Sky.horizon();
        int c = World.skyColor();
        float k = S.f("sky.haze");
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return (int) (r + (255 - r) * k) << 16 | (int) (g + (255 - g) * k) << 8 | (int) (b + (255 - b) * k);
    }

    public static void fog(FogData d) {
        // в воде, лаве и при слепоте туман не трогаем
        if (d == null || !World.skyActive() || d.environmentalEnd < 100) return;
        int c = horizon();
        d.color.set((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, d.color.w);
    }

    // рисуем в четвертях единицы интерфейса, чтобы линии могли быть тонкими
    private static void box(GuiGraphicsExtractor g, float x, float y, float w, int color) {
        int side = Math.max(1, Math.round(w * 4));
        int x0 = Math.round(x * 4 - side / 2f), y0 = Math.round(y * 4 - side / 2f);
        g.fill(x0, y0, x0 + side, y0 + side, color);
    }
    private static void line(GuiGraphicsExtractor g, float x1, float y1, float x2, float y2, float w, int color) {
        int n = Math.max(1, (int) Math.ceil(Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)) * 4));
        for (int i = 0; i <= n; i++) box(g, x1 + (x2 - x1) * i / n, y1 + (y2 - y1) * i / n, w, color);
    }
    private static void polar(GuiGraphicsExtractor g, double a, float from, float to, float w, int color) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        line(g, c * from, s * from, c * to, s * to, w, color);
    }
    private static void ring(GuiGraphicsExtractor g, float r, float w, int color, float part) {
        int n = (int) (r * 28) + 12;
        for (int i = 0; i < n * part; i++) {
            double a = Math.PI * 2 * i / n - Math.PI / 2;
            box(g, (float) Math.cos(a) * r, (float) Math.sin(a) * r, w, color);
        }
    }
    private static void open(GuiGraphicsExtractor g) {
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() / 2f);
    }

    static void crosshair(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        boolean dyn = S.i("ch.mode") == 1;
        float size = S.f("ch.size"), w = S.f("ch.thick"), gap = S.f("ch.gap");
        int shape = S.i("ch.shape");
        if (dyn && mc.player != null) {
            Vec3 v = mc.player.getDeltaMovement();
            gap += (float) Math.min(1, Math.hypot(v.x, v.z) * 4) * S.f("ch.dyn");
        }
        boolean red = S.on("ch.target") && mc.hitResult instanceof EntityHitResult e
                && e.getEntity() instanceof LivingEntity l && !l.isInvisible();
        int alpha = S.i("ch.alpha");
        int color = alpha << 24 | (red ? 0xFF3040 : S.rgb("ch", 0));

        open(g);
        if (dyn && S.on("ch.charge") && mc.player != null) {
            float charge = mc.player.getAttackStrengthScale(0);
            if (charge < 1) {
                g.pose().pushMatrix();
                g.pose().scale(0.25f, 0.25f);
                ring(g, size + gap + 4, Math.max(0.5f, w * 0.7f), color, charge);
                g.pose().popMatrix();
            }
        }
        if (dyn) g.pose().rotate(System.currentTimeMillis() % 100000L / 1000f * S.f("ch.spin"));
        g.pose().scale(0.25f, 0.25f);
        if (S.on("ch.outline")) shape(g, shape, size, gap, w + 1f, alpha << 24);
        shape(g, shape, size, gap, w, color);
        g.pose().popMatrix();
    }

    private static void shape(GuiGraphicsExtractor g, int shape, float s, float gap, float w, int c) {
        double q = Math.PI / 2;
        float end = gap + s;
        switch (shape) {
            case 0, 3 -> {
                for (int i = 0; i < 4; i++) polar(g, q * i, gap, end, w, c);
                if (shape == 3) box(g, 0, 0, w, c);
            }
            case 1 -> box(g, 0, 0, Math.max(w, s / 2), c);
            case 2 -> ring(g, end, w, c, 1);
            case 4 -> { line(g, -end, -end, end, -end, w, c); line(g, end, -end, end, end, w, c);
                        line(g, end, end, -end, end, w, c); line(g, -end, end, -end, -end, w, c); }
            case 5 -> {
                float h = s / 2 + 0.5f;
                for (int x = -1; x <= 1; x += 2) for (int y = -1; y <= 1; y += 2) {
                    line(g, x * end, y * end, x * (end - h), y * end, w, c);
                    line(g, x * end, y * end, x * end, y * (end - h), w, c);
                }
            }
            case 6 -> { for (int i = 0; i < 3; i++) polar(g, q * i, gap, end, w, c); }
            case 7 -> { for (int i = 0; i < 4; i++) polar(g, q * i + q / 2, gap, end, w, c); }
            case 8 -> { line(g, 0, -end, end, 0, w, c); line(g, end, 0, 0, end, w, c);
                        line(g, 0, end, -end, 0, w, c); line(g, -end, 0, 0, -end, w, c); }
            case 9 -> { line(g, 0, gap, -s, gap + s, w, c); line(g, 0, gap, s, gap + s, w, c); }
            case 10 -> {
                float px = 0, py = 0;
                for (int i = 0; i <= 40; i++) {
                    double t = Math.PI * 2 * i / 40;
                    float x = (float) Math.pow(Math.sin(t), 3) * end;
                    float y = (float) -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16 * end;
                    if (i > 0) line(g, px, py, x, y, w, c);
                    px = x; py = y;
                }
            }
            case 11 -> {
                for (int i = 0; i < 5; i++) {
                    double a = -q + Math.PI * 4 * i / 5, b = a + Math.PI * 4 / 5;
                    line(g, (float) Math.cos(a) * end, (float) Math.sin(a) * end,
                            (float) Math.cos(b) * end, (float) Math.sin(b) * end, w, c);
                }
            }
            default -> {
                int n = S.i("ch.rays");
                double turn = Math.toRadians(S.f("ch.angle")) - q;
                for (int i = 0; i < n; i++) polar(g, turn + Math.PI * 2 * i / n, gap, end, w, c);
                if (S.on("ch.dot")) box(g, 0, 0, w, c);
                if (S.on("ch.ring")) ring(g, end + 2, w, c, 1);
            }
        }
    }

    private static boolean previewing(int feature) {
        return !Hud.editing && Minecraft.getInstance().gui.screen() instanceof MenuScreen
                && MenuScreen.opened != null && MenuScreen.opened.feature == feature;
    }

    static void hitmarker(GuiGraphicsExtractor g) {
        long age = System.currentTimeMillis() - Hud.lastHit;
        float time = S.f("mark.time");
        if (age >= 0 && age < time && !previewing(Config.HITMARKER)) marker(g, age / time, 1 - age / time);
    }

    private static void marker(GuiGraphicsExtractor g, float t, float fade) {
        float len = S.f("mark.size"), w = S.f("mark.thick");
        float gap = S.f("mark.gap") + (S.on("mark.pop") ? t * 4 : 0);
        int color = Math.max(8, (int) (fade * 255)) << 24 | S.rgb("mark", 0);
        double q = Math.PI / 2;
        open(g);
        g.pose().scale(0.25f, 0.25f);
        switch (S.i("mark.style")) {
            case 0 -> { for (int i = 0; i < 4; i++) polar(g, q * i + q / 2, gap, gap + len, w, color); }
            case 1 -> { for (int i = 0; i < 4; i++) polar(g, q * i, gap, gap + len, w, color); }
            case 2 -> shape(g, 5, len, gap, w, color);
            case 3 -> ring(g, gap + len / 2, w, color, 1);
            case 4 -> shape(g, 8, len / 2, gap, w, color);
            case 5 -> { for (int i = 0; i < 4; i++) box(g, (float) Math.cos(q * i + q / 2) * (gap + len), (float) Math.sin(q * i + q / 2) * (gap + len), w * 2, color); }
            case 6 -> { for (int i = 0; i < 8; i++) polar(g, q / 2 * i, gap, gap + (i % 2 == 0 ? len : len / 2), w, color); }
            default -> { for (int i = 0; i < 12; i++) polar(g, Math.PI / 6 * i + 0.2, gap + t * len, gap + len * (1 + t), w, color); }
        }
        g.pose().popMatrix();
    }

    static void hud(GuiGraphicsExtractor g) {
        Config.enabled[Config.FOG] = false;
        // название неба при переключении
        if (Sky.active() && System.currentTimeMillis() - Sky.switched < 2000) {
            g.centeredText(Minecraft.getInstance().font, "Sky  " + Sky.name(), g.guiWidth() / 2, 24, 0xFFFFFFFF);
        }
    }

    static void overlay(MenuScreen screen, GuiGraphicsExtractor g) {
        if (previewing(Config.CHUNKS)) chunkDemo(g);
        boolean mark = previewing(Config.HITMARKER);
        if (!mark && !previewing(Config.CROSSHAIR)) return;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        // сколько места занимает фигура, чтобы подобрать увеличение
        float reach = mark ? S.f("mark.gap") + S.f("mark.size") * 2 + 4 : S.f("ch.gap") + S.f("ch.size") + 7;
        float zoom = Math.min(5, 44 / reach);
        Draw.round(g, cx - 52, cy - 52, 104, 104, 0xE6181824);
        g.centeredText(Minecraft.getInstance().font, "Превью", cx, cy - 64, 0xFFFFFFFF);
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(zoom, zoom);
        g.pose().translate(-g.guiWidth() / 2f, -g.guiHeight() / 2f);
        if (mark) {
            // удар повторяется по кругу, с настоящей длительностью
            float time = S.f("mark.time");
            float t = System.currentTimeMillis() % (long) (time + 500) / time;
            if (t < 1) marker(g, t, 1 - t);
            crosshair(g);
        } else {
            crosshair(g);
        }
        g.pose().popMatrix();
    }

    /** Схема выбранной анимации чанков, вид сбоку (для мостика и вихря условно). */
    private static void chunkDemo(GuiGraphicsExtractor g) {
        int mode = S.i("chunk.mode"), cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        float time = S.f("chunk.time"), high = S.f("chunk.height") / 2;
        float now = System.currentTimeMillis() % (long) (time * 2 + 900);
        Draw.round(g, cx - 66, cy - 62, 132, 112, 0xE6181824);
        g.centeredText(Minecraft.getInstance().font, ChunkAnim.MODES[mode], cx, cy - 57, 0xFFFFFFFF);
        g.enableScissor(cx - 64, cy - 46, cx + 64, cy + 48);
        for (int i = 0; i < 7; i++) {
            float start = i * time / 12 + (mode == 6 ? i % 3 * time / 6 : 0);
            float t = Math.clamp((now - start) / time, 0f, 1f), left = (1 - t) * (1 - t) * (1 - t);
            float dx = 0, dy = left * high, size = 16;
            if (mode == 1) dy = -dy;
            if (mode == 2) { dx = (i < 3 ? 1 : -1) * left * 20; dy = left * high * 0.5f; }
            if (mode == 3) { float b = t - 1; dy = -(2.70158f * b * b * b + 1.70158f * b * b) * high * 0.5f; }
            if (mode == 5) { size = 16 * (1 - left); dy = 0; }
            if (t <= 0 && mode == 5) continue;
            g.pose().pushMatrix();
            g.pose().translate(cx - 54 + i * 18 + dx, cy + 20 + dy);
            if (mode == 4) g.pose().rotate(left * 3.14159f);
            int half = Math.round(size / 2);
            g.fill(-half, -half, half, half, 0xFF6B4A32);
            g.fill(-half, -half, half, -half + Math.max(1, half / 2), 0xFF5DAA3C);
            g.pose().popMatrix();
        }
        g.disableScissor();
    }

    static boolean wheel(MenuScreen screen, double mx, double my, double dy) {
        if (!screen.editing) return false;
        for (int id = 0; id < Hud.bounds.length; id++) {
            int[] b = Hud.bounds[id];
            if (b[2] <= 0 || mx < b[0] || my < b[1] || mx > b[0] + b[2] || my > b[1] + b[3]) continue;
            String key = "scale." + id;
            if (!S.ALL.containsKey(key)) continue;
            S.set(key, S.f(key) + (float) Math.signum(dy) * 0.05f);
            Config.save();
            break;
        }
        return true;
    }
}
