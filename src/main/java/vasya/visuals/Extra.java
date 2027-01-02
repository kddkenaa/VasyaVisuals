package vasya.visuals;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.core.particles.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class Extra {
    private record Fx(Vec3 pos, long start, boolean kill) {}
    private static final List<Fx> FX = new ArrayList<>();
    private static final Random RND = new Random();
    private static long screenKill;
    private static int shownStyle = -1;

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

        into(Config.KILL, "Дополнительно");
        S.pick("kill.extra", "Эффект в мире", 0, "нет", "сердца", "души", "сакура", "снежный взрыв", "фейерверк",
                "молнии", "ноты", "портал", "торнадо огня");
        S.pick("kill.shape", "3D фигура", 0, "нет", "тройная волна", "звезда", "клетка", "спираль вверх", "купол");
        S.pick("kill.screen", "На экране", 0, "нет", "вспышка", "рамка", "конфетти", "лучи", "кольцо");

        into(Config.BURST, "Дополнительно");
        S.pick("hit.extra", "Частицы удара", 0, "нет", "криты", "чары", "сердца", "молнии", "ноты", "снег", "сакура", "души");
        S.pick("hit.shape", "3D фигура", 0, "нет", "волна", "звезда", "крест", "клетка", "купол");

        into(Config.ESP, "Фигура при наведении");
        S.pick("target.shape", "Фигура", 0, "нет", "ромб над головой", "корона", "орбиты", "спираль", "клетка", "звезда под ногами", "двойное кольцо");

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
        boolean preview = previewing(Config.KILL);
        int style = S.i("kill.screen");
        // в меню эффект показывается один раз, когда выбрали другой вариант
        if (preview && shownStyle >= 0 && style != shownStyle) screenKill = System.currentTimeMillis();
        shownStyle = preview ? style : -1;
        long age = System.currentTimeMillis() - screenKill;
        if (style == 0 || age < 0 || age >= 900 || !preview && !Config.enabled[Config.KILL]) return;
        float t = age / 900f, fade = 1 - t;
        int rgb = Config.color(0) & 0xFFFFFF, w = g.guiWidth(), h = g.guiHeight();
        switch (style) {
            case 1 -> g.fill(0, 0, w, h, (int) (fade * fade * 90) << 24 | rgb);
            case 2 -> {
                int c = (int) (fade * 220) << 24 | rgb, b = 3;
                g.fill(0, 0, w, b, c); g.fill(0, h - b, w, h, c);
                g.fill(0, b, b, h - b, c); g.fill(w - b, b, w, h - b, c);
            }
            case 3 -> {
                Random r = new Random(screenKill);
                for (int i = 0; i < 90; i++) {
                    int x = r.nextInt(w), y = (int) (-r.nextInt(h / 2 + 1) + t * h * (0.8f + r.nextFloat()));
                    int c = java.awt.Color.HSBtoRGB(r.nextFloat(), 0.7f, 1) & 0xFFFFFF;
                    g.fill(x, y, x + 2, y + 4, (int) (fade * 255) << 24 | c);
                }
            }
            default -> {
                open(g);
                g.pose().scale(0.25f, 0.25f);
                int c = (int) (fade * 200) << 24 | rgb;
                if (style == 4) for (int i = 0; i < 16; i++) polar(g, Math.PI / 8 * i, 20 + t * 60, 40 + t * 90, 1, c);
                else ring(g, 12 + t * 70, 1.5f, c, 1);
                g.pose().popMatrix();
            }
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

    private static void spawn(ParticleOptions p, double x, double y, double z, double vx, double vy, double vz) {
        Minecraft.getInstance().particleEngine.createParticle(p, x, y, z, vx, vy, vz);
    }
    private static void cloud(ParticleOptions p, double x, double y, double z, int n, double spread, double speed) {
        for (int i = 0; i < n; i++)
            spawn(p, x + RND.nextGaussian() * spread, y + RND.nextGaussian() * spread, z + RND.nextGaussian() * spread,
                    RND.nextGaussian() * speed, RND.nextGaussian() * speed, RND.nextGaussian() * speed);
    }

    static void hit(Entity e) {
        try {
            if (!Config.enabled[Config.BURST]) return;
            double x = e.getX(), y = e.getY() + e.getBbHeight() / 2, z = e.getZ();
            if (S.i("hit.shape") > 0) FX.add(new Fx(new Vec3(x, y, z), System.currentTimeMillis(), false));
            switch (S.i("hit.extra")) {
                case 1 -> cloud(ParticleTypes.CRIT, x, y, z, 20, 0.2, 0.4);
                case 2 -> cloud(ParticleTypes.ENCHANTED_HIT, x, y, z, 24, 0.2, 0.4);
                case 3 -> cloud(ParticleTypes.HEART, x, y, z, 6, 0.4, 0);
                case 4 -> cloud(ParticleTypes.ELECTRIC_SPARK, x, y, z, 24, 0.3, 0.3);
                case 5 -> cloud(ParticleTypes.NOTE, x, y, z, 8, 0.4, 0.5);
                case 6 -> cloud(ParticleTypes.SNOWFLAKE, x, y, z, 24, 0.3, 0.08);
                case 7 -> cloud(ParticleTypes.CHERRY_LEAVES, x, y, z, 20, 0.5, 0.1);
                case 8 -> cloud(ParticleTypes.SOUL, x, y, z, 10, 0.3, 0.05);
                default -> {}
            }
        } catch (Throwable error) {
            error.printStackTrace();
        }
    }

    static void kill(double x, double y, double z) {
        try {
            screenKill = System.currentTimeMillis();
            if (S.i("kill.shape") > 0) FX.add(new Fx(new Vec3(x, y + 1, z), screenKill, true));
            switch (S.i("kill.extra")) {
                case 1 -> cloud(ParticleTypes.HEART, x, y + 1, z, 20, 0.7, 0);
                case 2 -> cloud(ParticleTypes.SOUL, x, y + 1, z, 30, 0.5, 0.08);
                case 3 -> cloud(ParticleTypes.CHERRY_LEAVES, x, y + 2, z, 60, 0.9, 0.1);
                case 4 -> cloud(ParticleTypes.SNOWFLAKE, x, y + 1, z, 80, 0.3, 0.2);
                case 5 -> cloud(ParticleTypes.FIREWORK, x, y + 2, z, 80, 0.1, 0.22);
                case 6 -> cloud(ParticleTypes.ELECTRIC_SPARK, x, y + 1, z, 70, 0.6, 0.5);
                case 7 -> cloud(ParticleTypes.NOTE, x, y + 1.5, z, 24, 0.8, 0.5);
                case 8 -> cloud(ParticleTypes.PORTAL, x, y + 1, z, 100, 0.3, 0.9);
                case 9 -> {
                    for (int i = 0; i < 90; i++) {
                        double a = i * 0.45, r = 0.2 + i * 0.012;
                        spawn(ParticleTypes.FLAME, x + Math.cos(a) * r, y + i * 0.035, z + Math.sin(a) * r,
                                -Math.sin(a) * 0.06, 0.02, Math.cos(a) * 0.06);
                    }
                }
                default -> {}
            }
        } catch (Throwable error) {
            error.printStackTrace();
        }
    }

    private static void beam(Shapes.Mesh m, Vec3 a, Vec3 b, double w, float alpha) {
        m.quad(a.add(0, -w, 0), alpha, a.add(0, w, 0), alpha, b.add(0, w, 0), alpha, b.add(0, -w, 0), alpha, 0);
        m.quad(a.add(-w, 0, 0), alpha, a.add(w, 0, 0), alpha, b.add(w, 0, 0), alpha, b.add(-w, 0, 0), alpha, 0);
    }
    private static Vec3 at(Vec3 c, double angle, double r, double y) {
        return c.add(Math.cos(angle) * r, y, Math.sin(angle) * r);
    }
    private static void circle(Shapes.Mesh m, Vec3 c, double r, double y, float alpha) {
        for (int i = 0; i < 32; i++)
            beam(m, at(c, i * Math.PI / 16, r, y), at(c, (i + 1) * Math.PI / 16, r, y), 0.015, alpha);
    }
    private static void star(Shapes.Mesh m, Vec3 c, double r, double turn, float alpha) {
        for (int i = 0; i < 5; i++)
            beam(m, at(c, turn + i * Math.PI * 0.8, r, 0), at(c, turn + (i + 1) * Math.PI * 0.8, r, 0), 0.02, alpha);
    }
    private static void cage(Shapes.Mesh m, Vec3 c, double r, double h, double turn, float alpha) {
        for (int i = 0; i < 4; i++) {
            double a = turn + i * Math.PI / 2, b = a + Math.PI / 2;
            beam(m, at(c, a, r, 0), at(c, b, r, 0), 0.015, alpha);
            beam(m, at(c, a, r, h), at(c, b, r, h), 0.015, alpha);
            beam(m, at(c, a, r, 0), at(c, a, r, h), 0.015, alpha);
        }
    }
    private static void dome(Shapes.Mesh m, Vec3 c, double r, float alpha) {
        for (int i = 0; i < 5; i++) {
            double lat = i * Math.PI / 10;
            circle(m, c, Math.cos(lat) * r, Math.sin(lat) * r, alpha);
        }
    }
    private static void spiral(Shapes.Mesh m, Vec3 c, double r, double h, double turn, float alpha) {
        for (int i = 0; i < 60; i++)
            beam(m, at(c, turn + i * 0.3, r, h * i / 60), at(c, turn + (i + 1) * 0.3, r, h * (i + 1) / 60), 0.02, alpha);
    }

    static void shapes(Shapes.Mesh m, float partial) {
        long now = System.currentTimeMillis();
        float life = S.f("3d.time") * 1000;
        FX.removeIf(f -> now - f.start() >= life);
        for (Fx f : FX) {
            float t = (now - f.start()) / life, a = 1 - t;
            Vec3 p = f.pos();
            double r = (0.3 + t * 1.5) * (f.kill() ? 1.8 : 1);
            if (f.kill()) {
                switch (S.i("kill.shape")) {
                    case 1 -> { for (int i = 0; i < 3; i++) circle(m, p, r * (1 + i * 0.5), -0.9, a / (i + 1)); }
                    case 2 -> star(m, p, r, t * 4, a);
                    case 3 -> cage(m, p.add(0, -1, 0), 0.7 + t, 2.2, t * 3, a);
                    case 4 -> spiral(m, p.add(0, -1, 0), 0.9, 3.5 * Math.min(1, t * 2), t * 6, a);
                    case 5 -> dome(m, p.add(0, -1, 0), r, a);
                    default -> {}
                }
            } else {
                switch (S.i("hit.shape")) {
                    case 1 -> circle(m, p, r, 0, a);
                    case 2 -> star(m, p, r, t * 3, a);
                    case 3 -> {
                        for (int i = 0; i < 4; i++) {
                            double ang = i * Math.PI / 2 + Math.PI / 4;
                            beam(m, at(p, ang, r * 0.4, 0), at(p, ang, r, 0), 0.025, a);
                        }
                    }
                    case 4 -> cage(m, p.add(0, -r / 2, 0), r * 0.7, r, t * 3, a);
                    case 5 -> dome(m, p, r, a);
                    default -> {}
                }
            }
        }

        if (!Config.enabled[Config.ESP] || S.i("target.shape") == 0) return;
        LivingEntity e = Hud.currentTarget(Minecraft.getInstance());
        if (e == null) return;
        Vec3 p = e.getPosition(partial);
        double r = e.getBbWidth() * 0.8 + 0.2, h = e.getBbHeight(), turn = now % 100000L / 600.0;
        switch (S.i("target.shape")) {
            case 1 -> {
                Vec3 mid = p.add(0, h + 0.55 + Math.sin(turn) * 0.08, 0);
                for (int i = 0; i < 4; i++) {
                    Vec3 s = at(mid, turn + i * Math.PI / 2, 0.22, 0), n = at(mid, turn + (i + 1) * Math.PI / 2, 0.22, 0);
                    m.quad(mid.add(0, 0.32, 0), 1, s, 0.6f, n, 0.6f, mid.add(0, 0.32, 0), 1, 0);
                    m.quad(mid.add(0, -0.32, 0), 1, s, 0.6f, n, 0.6f, mid.add(0, -0.32, 0), 1, 0);
                }
            }
            case 2 -> {
                for (int i = 0; i < 8; i++) {
                    double a = turn / 2 + i * Math.PI / 4;
                    Vec3 tip = at(p, a + Math.PI / 8, r * 0.7, h + 0.55);
                    beam(m, at(p, a, r * 0.7, h + 0.2), tip, 0.02, 1);
                    beam(m, tip, at(p, a + Math.PI / 4, r * 0.7, h + 0.2), 0.02, 1);
                }
                circle(m, p, r * 0.7, h + 0.2, 1);
            }
            case 3 -> {
                for (int k = 0; k < 3; k++) for (int i = 0; i < 10; i++) {
                    double a = turn * 1.5 + k * Math.PI * 2 / 3 - i * 0.12;
                    double y = h / 2 + Math.sin(a + k * 2) * h * 0.35;
                    beam(m, at(p, a, r, y), at(p, a - 0.12, r, y), 0.045 - i * 0.004, 1 - i / 10f);
                }
            }
            case 4 -> spiral(m, p, r, h, turn, 0.8f);
            case 5 -> cage(m, p, r, h + 0.1, turn / 3, 0.9f);
            case 6 -> star(m, p.add(0, 0.05, 0), r * 1.6, turn / 2, 1);
            case 7 -> { circle(m, p, r, 0.05, 1); circle(m, p, r * 1.35, 0.05, 0.6f); }
            default -> {}
        }
    }
}
