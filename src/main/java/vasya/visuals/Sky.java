package vasya.visuals;

import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/** Живое небо: купол вокруг камеры с анимированными эффектами. */
final class Sky {
    private static final int STARS = 1, AURORA = 2, NEBULA = 4, MOON = 8, SUN = 16, RINGS = 32,
            COMETS = 64, SHOWER = 128, PETALS = 256, STORM = 512, SNOW = 1024, BUBBLES = 2048, FIREFLIES = 4096;

    private record Preset(String name, int top, int mid, int horizon, int accent, int flags) {}

    private static final Preset[] PRESETS = {
            new Preset("Aurora Night", 0x04102A, 0x0B2348, 0x11505E, 0x8C78FF, STARS | AURORA | COMETS),
            new Preset("Sunset", 0x5A2D6B, 0xE676AE, 0xFFD97A, 0xFFE3C0, STARS | COMETS),
            new Preset("Nebula", 0x1A0F3D, 0x341A66, 0x8A3C99, 0x6A66D8, STARS | NEBULA | COMETS),
            new Preset("Blood Moon", 0x1E0306, 0x430A0E, 0x6B1418, 0xFF4A3A, STARS | MOON | COMETS),
            new Preset("Cyber", 0x2E0C5C, 0x7A1FB8, 0xFF6CF0, 0xE6C8FF, STARS | RINGS | COMETS),
            new Preset("Synthwave", 0x2D0F4E, 0x5E1A73, 0xFF5FA8, 0xFFD36B, STARS | SUN | COMETS),
            new Preset("Midnight Galaxy", 0x0E0A2A, 0x1C1250, 0x33226B, 0xF2F4FF, STARS | MOON | NEBULA | COMETS),
            new Preset("Void", 0x010103, 0x05040C, 0x17132E, 0xFFFFFF, STARS | COMETS),
            new Preset("Twilight", 0x3B1F5E, 0x76397F, 0xFFC9A8, 0xFFD6EC, STARS | COMETS),
            new Preset("Sakura Sunset", 0x9A6AA8, 0xFFB8E4, 0xFFE9C8, 0xFFF0F6, PETALS | COMETS),
            new Preset("Meteor Shower", 0x030A1C, 0x0A1638, 0x16284F, 0xFFB45A, STARS | SHOWER),
            new Preset("Thunderstorm", 0x1C1F2A, 0x2A2E3A, 0x4A4F5E, 0xC8D4FF, STORM),
            new Preset("Emerald Dawn", 0x06231F, 0x0F5A48, 0xC8F29A, 0x9CFF8A, STARS | FIREFLIES | AURORA),
            new Preset("Deep Ocean", 0x020B24, 0x063A66, 0x0E8C99, 0x66E0FF, AURORA | BUBBLES),
            new Preset("Frost", 0x17345C, 0x5C93C4, 0xDCF3FF, 0xCFF6FF, STARS | SNOW | AURORA)};

    static String[] names() {
        String[] names = new String[PRESETS.length + 1];
        names[0] = "только цвет";
        for (int i = 0; i < PRESETS.length; i++) names[i + 1] = PRESETS[i].name();
        return names;
    }

    private static int current = -1, previous = -1;
    static long switched;
    private static long lastFrame;
    private static float time;

    static boolean active() { return Config.enabled[Config.SKY] && S.i("sky.style") > 0; }
    static String name() { return PRESETS[S.i("sky.style") - 1].name(); }
    static int color() { return PRESETS[S.i("sky.style") - 1].mid(); }
    static int horizon() { return PRESETS[S.i("sky.style") - 1].horizon(); }

    private static Shapes.Mesh mesh;
    private static float radius, opacity;

    static void draw(Shapes.Mesh target) {
        var client = Minecraft.getInstance();
        if (!active() || client.level == null || client.player == null || client.level.dimension() != Level.OVERWORLD
                || client.player.isUnderWater() || client.player.isInLava()) return;
        long now = System.currentTimeMillis();
        time += Math.min(0.1f, (now - lastFrame) / 1000f) * S.f("sky.speed");
        lastFrame = now;
        int wanted = S.i("sky.style") - 1;
        if (wanted != current) {
            previous = current < 0 ? wanted : current;
            current = wanted;
            switched = now;
        }
        float k = Math.min(1, (now - switched) / 1500f);
        mesh = target;
        radius = Math.max(96, client.options.getEffectiveRenderDistance() * 16 * 2.2f);

        Preset a = PRESETS[previous], b = PRESETS[current];
        background(a, b, k);
        if (k < 1) effects(a, 1 - k);
        effects(b, k);
    }

    private static void background(Preset a, Preset b, float k) {
        float[] levels = {-1.5708f, -0.9f, -0.4f, -0.15f, 0, 0.05f, 0.1f, 0.15f, 0.2f, 0.26f, 0.33f, 0.4f,
                0.48f, 0.57f, 0.67f, 0.78f, 0.9f, 1.03f, 1.18f, 1.36f, 1.5708f};
        for (int j = 0; j + 1 < levels.length; j++) {
            int low = 0xFF000000 | mix(gradient(a, levels[j]), gradient(b, levels[j]), k);
            int high = 0xFF000000 | mix(gradient(a, levels[j + 1]), gradient(b, levels[j + 1]), k);
            for (int i = 0; i < 64; i++) {
                float from = i * 6.28318f / 64, to = (i + 1) * 6.28318f / 64;
                quad(1, from, levels[j], low, to, levels[j], low, to, levels[j + 1], high, from, levels[j + 1], high);
            }
        }
    }

    private static int gradient(Preset p, float elevation) {
        if (elevation <= 0) return p.horizon();
        if (elevation < 0.4f) return mix(p.horizon(), p.mid(), smooth(elevation / 0.4f));
        return mix(p.mid(), p.top(), smooth(Math.min(1, (elevation - 0.4f) / 0.8f)));
    }

    /** Наполовину сглаженный переход: без заметных полос на стыках. */
    private static float smooth(float x) { return (x + x * x * (3 - 2 * x)) / 2; }

    private static int mix(int a, int b, float k) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            result |= (int) (from + (to - from) * k) << shift;
        }
        return result;
    }

    private static void effects(Preset p, float strength) {
        opacity = strength;
        int f = p.flags(), accent = p.accent();
        if ((f & NEBULA) != 0) {
            for (int i = 0; i < 7; i++) {
                float az = i * 0.9f + time * 0.012f, el = 0.35f + (i % 3) * 0.25f;
                cloud(0.93f, i, az, el, 0.3f + 0.04f * sin(time * 0.4f + i), i % 2 == 0 ? accent : 0xB050C8, 0.15f);
            }
        }
        if ((f & AURORA) != 0) aurora(accent);
        if ((f & STARS) != 0) {
            Random r = new Random(7);
            int count = S.i("sky.stars");
            for (int i = 0; i < count; i++) {
                float az = r.nextFloat() * 6.283f + time * 0.004f, el = 0.05f + r.nextFloat() * 1.45f;
                float twinkle = 0.55f + 0.45f * sin(time * (1 + r.nextFloat() * 2) + i);
                float big = r.nextFloat(), size = 0.0016f + big * big * 0.0026f;
                int tone = i % 5 == 0 ? 0xFFD9EC : i % 7 == 0 ? 0xCFE4FF : 0xFFFFFF;
                star(az, el, size, tone, twinkle, big > 0.9f);
            }
        }
        if ((f & MOON) != 0) {
            float pulse = 0.85f + 0.15f * sin(time * 1.5f);
            disc(0.89f, 0.6f, 0.65f, 0.2f * pulse, accent, 0.55f);
            solid(0.87f, 0.6f, 0.65f, 0.085f, argb(accent, 1), argb(mix(accent, 0xFFFFFF, 0.35f), 1));
            // мягкие кратеры
            disc(0.868f, 0.575f, 0.67f, 0.028f, mix(accent, 0x000000, 0.35f), 0.55f);
            disc(0.868f, 0.63f, 0.625f, 0.02f, mix(accent, 0x000000, 0.35f), 0.5f);
            disc(0.868f, 0.615f, 0.695f, 0.014f, mix(accent, 0x000000, 0.35f), 0.45f);
        }
        if ((f & SUN) != 0) {
            disc(0.89f, 3.14159f, 0.1f, 0.5f, 0xFF5FA8, 0.5f);
            solid(0.87f, 3.14159f, 0.1f, 0.22f, argb(0xFF8A4C, 1), argb(0xFFF08A, 1));
        }
        if ((f & RINGS) != 0) {
            for (int i = 0; i < 3; i++) {
                float el = 0.35f + i * 0.28f + 0.04f * sin(time * 0.8f + i * 2);
                float glow = 0.25f + 0.2f * sin(time * 2 + i * 1.7f);
                for (int n = 0; n < 96; n++) {
                    float from = n * 6.28318f / 96, to = (n + 1) * 6.28318f / 96;
                    band(0.9f, from, el - 0.022f, 0, el + 0.006f, argb(accent, glow), to, el - 0.022f, el + 0.006f);
                    band(0.9f, from, el + 0.006f, argb(accent, glow), el + 0.034f, 0, to, el + 0.006f, el + 0.034f);
                    band(0.899f, from, el + 0.002f, 0, el + 0.006f, argb(0xFFFFFF, glow * 1.4f), to, el + 0.002f, el + 0.006f);
                    band(0.899f, from, el + 0.006f, argb(0xFFFFFF, glow * 1.4f), el + 0.01f, 0, to, el + 0.006f, el + 0.01f);
                }
            }
        }
        if ((f & COMETS) != 0) comets(6, 7, 0xFFFFFF);
        if ((f & SHOWER) != 0) {
            comets(36, 3.5f, 0xFFFFFF);
            comets(5, 5, accent);
        }
        if ((f & PETALS) != 0) drift(70, -0.04f, 0.009f, 0xFFF0F6, PETALS);
        if ((f & SNOW) != 0) drift(180, -0.06f, 0.004f, 0xFFFFFF, SNOW);
        if ((f & BUBBLES) != 0) drift(90, 0.05f, 0.007f, accent, BUBBLES);
        if ((f & FIREFLIES) != 0) {
            Random r = new Random(23);
            for (int i = 0; i < 70; i++) {
                float az = r.nextFloat() * 6.283f + 0.08f * sin(time * 0.6f + i);
                float el = 0.03f + r.nextFloat() * 0.35f + 0.04f * sin(time * 0.9f + i * 3);
                float light = 0.5f + 0.5f * sin(time * 2 + i);
                disc(0.86f, az, el, 0.018f, accent, 0.6f * light);
                disc(0.859f, az, el, 0.004f, 0xFFFFFF, light);
            }
        }
        if ((f & STORM) != 0) storm(accent);
    }

    private static void aurora(int color) {
        for (int layer = 0; layer < 3; layer++) {
            int c = layer == 1 ? mix(color, 0x3CFFC0, 0.6f) : color;
            int edge = mix(c, 0xFFFFFF, 0.45f);
            float depth = 0.92f - layer * 0.005f;
            for (int i = 0; i < 180; i++) {
                float a = i * 6.28318f / 180, b = (i + 1) * 6.28318f / 180;
                float lowA = wave(a, layer), lowB = wave(b, layer);
                float ga = glow(a, layer), gb = glow(b, layer);
                // снизу мягкий край, яркая кромка, потом лучи разной высоты
                quad(depth, a, lowA - 0.06f, argb(c, 0), b, lowB - 0.06f, argb(c, 0), b, lowB, argb(edge, gb), a, lowA, argb(edge, ga));
                quad(depth, a, lowA, argb(edge, ga), b, lowB, argb(edge, gb),
                        b, lowB + 0.07f, argb(c, gb * 0.7f), a, lowA + 0.07f, argb(c, ga * 0.7f));
                quad(depth, a, lowA + 0.07f, argb(c, ga * 0.7f), b, lowB + 0.07f, argb(c, gb * 0.7f),
                        b, lowB + ray(b, layer), argb(c, 0), a, lowA + ray(a, layer), argb(c, 0));
            }
        }
    }

    private static float wave(float a, int layer) {
        return 0.28f + layer * 0.17f + 0.09f * sin(3 * a + time * 0.35f + layer * 2) + 0.04f * sin(7 * a - time * 0.6f);
    }

    private static float ray(float a, int layer) {
        return 0.32f + 0.09f * sin(23 * a + time * 0.7f + layer) + 0.06f * sin(41 * a - time * 0.9f);
    }

    private static float glow(float a, int layer) {
        float base = 0.08f + 0.3f * (0.5f + 0.5f * sin(4 * a + time * 0.5f + layer * 2.5f));
        return base * (0.8f + 0.2f * sin(31 * a - time * 1.3f + layer * 4));
    }

    private static void comets(int count, float period, int color) {
        for (int i = 0; i < count; i++) {
            float cycle = time / period + i * 0.6180339f;
            float t = (cycle - (float) Math.floor(cycle)) * 4;
            if (t > 1) continue;
            Random r = new Random((long) Math.floor(cycle) * 341873128712L + i * 132897987541L);
            float az = r.nextFloat() * 6.283f + t * 0.35f, el = 0.35f + r.nextFloat() * 0.8f - t * 0.2f;
            float fade = sin(t * 3.14159f);
            streak(0.85f, az, el, az - 0.16f, el + 0.09f, 0.009f, color, fade * 0.45f);
            streak(0.848f, az, el, az - 0.11f, el + 0.062f, 0.0022f, 0xFFFFFF, fade);
            disc(0.84f, az, el, 0.022f, color, fade * 0.7f);
            disc(0.839f, az, el, 0.006f, 0xFFFFFF, fade);
        }
    }

    /** Лепестки и снег падают (speed < 0), пузырьки поднимаются. */
    private static void drift(int count, float speed, float size, int color, int kind) {
        Random r = new Random(count);
        for (int i = 0; i < count; i++) {
            float az = r.nextFloat() * 6.283f, phase = r.nextFloat(), own = 0.6f + r.nextFloat() * 0.8f;
            float pos = phase + time * speed * own;
            pos -= (float) Math.floor(pos);
            float el = -0.1f + pos * 1.4f, x = az + 0.05f * sin(time * own + i);
            float alpha = 0.9f * sin(pos * 3.14159f), s = size * own;
            if (kind == PETALS) petal(0.83f, x, el, s * 1.3f, time * own + i, color, alpha);
            else if (kind == BUBBLES) bubble(0.83f, x, el, s, color, alpha);
            else {
                disc(0.83f, x, el, s * 1.9f, color, alpha * 0.45f);
                disc(0.829f, x, el, s * 0.8f, 0xFFFFFF, alpha);
            }
        }
    }

    private static void storm(int color) {
        Random r = new Random(11);
        for (int i = 0; i < 24; i++) {
            float az = r.nextFloat() * 6.283f + time * (0.015f + r.nextFloat() * 0.02f);
            cloud(0.93f, i + 40, az, 0.15f + r.nextFloat() * 0.9f, 0.17f + r.nextFloat() * 0.15f,
                    i % 2 == 0 ? 0x0E1016 : 0x606678, 0.3f);
        }
        float cycle = time / 5;
        float t = (cycle - (float) Math.floor(cycle)) * 5;
        if (t > 0.35f) return;
        Random bolt = new Random((long) Math.floor(cycle));
        float flash = 1 - t / 0.35f, az = bolt.nextFloat() * 6.283f, el = 0.8f;
        disc(0.88f, az, 0.5f, 0.6f, color, 0.5f * flash);
        while (el > 0.02f) {
            float nextAz = az + (bolt.nextFloat() - 0.5f) * 0.12f, nextEl = el - 0.1f;
            line(0.861f, az, el, nextAz, nextEl, 0.022f, color, 0.4f * flash);
            line(0.86f, az, el, nextAz, nextEl, 0.005f, 0xFFFFFF, flash);
            az = nextAz;
            el = nextEl;
        }
    }

    // ---------- примитивы на куполе: az по кругу, el вверх (радианы) ----------

    private static float sin(float x) { return (float) Math.sin(x); }

    private static int argb(int rgb, float alpha) {
        return (int) (Math.clamp(alpha * opacity, 0f, 1f) * 255) << 24 | rgb;
    }

    /** Ширина по кругу: у зенита круг шире по azimuth, чтобы не сплющивался. */
    private static float wide(float el, float size) {
        return size / Math.max(0.2f, (float) Math.cos(el));
    }

    /** Звезда: розоватый или голубой ореол и белое ядро, у крупных тонкие лучи. */
    private static void star(float az, float el, float size, int tone, float alpha, boolean rays) {
        glow(0.912f, az, el, size * 3.2f, tone, alpha * 0.3f, 6);
        glow(0.91f, az, el, size * 1.25f, 0xFFFFFF, alpha, 6);
        if (!rays) return;
        int c = argb(0xFFFFFF, alpha * 0.8f), clear = argb(tone, 0);
        float len = size * 6, thin = size * 0.45f;
        for (int side = -1; side <= 1; side += 2) {
            quad(0.909f, az, el - thin, c, az + side * wide(el, len), el, clear, az, el + thin, c, az, el, c);
            quad(0.909f, az - wide(el, thin), el, c, az, el + side * len, clear, az + wide(el, thin), el, c, az, el, c);
        }
    }

    /** Свечение без твёрдого края, segments граней. */
    private static void glow(float depth, float az, float el, float size, int rgb, float alpha, int segments) {
        int center = argb(rgb, alpha), edge = argb(rgb, 0);
        float w = wide(el, size);
        for (int i = 0; i < segments; i++) {
            float p = i * 6.28318f / segments, q = (i + 1) * 6.28318f / segments;
            quad(depth, az, el, center, az, el, center,
                    az + w * (float) Math.cos(p), el + size * sin(p), edge,
                    az + w * (float) Math.cos(q), el + size * sin(q), edge);
        }
    }

    /** Мягкое свечение: яркий центр, плавное (в два кольца) затухание. */
    private static void disc(float depth, float az, float el, float size, int rgb, float alpha) {
        int segments = size > 0.1f ? 24 : size > 0.015f ? 16 : 7;
        if (size <= 0.015f) {
            glow(depth, az, el, size, rgb, alpha, segments);
            return;
        }
        int center = argb(rgb, alpha), half = argb(rgb, alpha * 0.4f), edge = argb(rgb, 0);
        float w = wide(el, size);
        for (int i = 0; i < segments; i++) {
            float p = i * 6.28318f / segments, q = (i + 1) * 6.28318f / segments;
            float cp = (float) Math.cos(p), sp = sin(p), cq = (float) Math.cos(q), sq = sin(q);
            quad(depth, az, el, center, az, el, center,
                    az + w * 0.5f * cp, el + size * 0.5f * sp, half, az + w * 0.5f * cq, el + size * 0.5f * sq, half);
            quad(depth, az + w * 0.5f * cp, el + size * 0.5f * sp, half, az + w * cp, el + size * sp, edge,
                    az + w * cq, el + size * sq, edge, az + w * 0.5f * cq, el + size * 0.5f * sq, half);
        }
    }

    /** Клуб из нескольких пятен разного размера. */
    private static void cloud(float depth, int seed, float az, float el, float size, int rgb, float alpha) {
        Random r = new Random(seed * 7919L + 3);
        disc(depth, az, el, size, rgb, alpha);
        for (int i = 0; i < 5; i++) {
            float dx = (r.nextFloat() - 0.5f) * size * 2.2f, dy = (r.nextFloat() - 0.5f) * size * 0.9f;
            disc(depth, az + wide(el, dx), el + dy, size * (0.3f + r.nextFloat() * 0.45f), rgb, alpha * 0.85f);
        }
    }

    /** Плотный круг (луна, солнце) с гладким краем и градиентом снизу вверх. */
    private static void solid(float depth, float az, float el, float size, int bottom, int top) {
        float w = wide(el, size), soft = 1.035f;
        int center = mixArgb(bottom, top, 0.5f);
        for (int i = 0; i < 72; i++) {
            float p = i * 6.28318f / 72, q = (i + 1) * 6.28318f / 72;
            float cp = (float) Math.cos(p), sp = sin(p), cq = (float) Math.cos(q), sq = sin(q);
            int a = mixArgb(bottom, top, (sp + 1) / 2), b = mixArgb(bottom, top, (sq + 1) / 2);
            quad(depth, az, el, center, az, el, center, az + w * cp, el + size * sp, a, az + w * cq, el + size * sq, b);
            quad(depth, az + w * cp, el + size * sp, a, az + w * soft * cp, el + size * soft * sp, a & 0xFFFFFF,
                    az + w * soft * cq, el + size * soft * sq, b & 0xFFFFFF, az + w * cq, el + size * sq, b);
        }
    }

    private static int mixArgb(int a, int b, float k) {
        return a & 0xFF000000 | mix(a, b, k);
    }

    /** Полоса между двумя отрезками неба: свой цвет снизу и сверху. */
    private static void band(float depth, float from, float low, int lowColor, float high, int highColor,
                             float to, float toLow, float toHigh) {
        quad(depth, from, low, lowColor, to, toLow, lowColor, to, toHigh, highColor, from, high, highColor);
    }

    /** Хвост кометы: яркий посередине у головы, края и конец прозрачные. */
    private static void streak(float depth, float az, float el, float tailAz, float tailEl, float half,
                               int rgb, float alpha) {
        int head = argb(rgb, alpha), clear = argb(rgb, 0);
        for (int side = -1; side <= 1; side += 2) {
            quad(depth, az, el, head, az, el + side * half, clear, tailAz, tailEl, clear, tailAz, tailEl, clear);
        }
    }

    /** Отрезок молнии с прозрачными краями. */
    private static void line(float depth, float a1, float e1, float a2, float e2, float half, int rgb, float alpha) {
        int c = argb(rgb, alpha), clear = argb(rgb, 0);
        for (int side = -1; side <= 1; side += 2) {
            quad(depth, a1, e1, c, a2, e2, c, a2 + side * half, e2, clear, a1 + side * half, e1, clear);
        }
    }

    /** Лепесток: вытянутый, крутится на лету. */
    private static void petal(float depth, float az, float el, float size, float turn, int rgb, float alpha) {
        int center = argb(rgb, alpha), edge = argb(0xFF9FD0, alpha * 0.25f);
        float c = (float) Math.cos(turn), s = sin(turn);
        for (int i = 0; i < 12; i++) {
            float p = i * 6.28318f / 12, q = (i + 1) * 6.28318f / 12;
            float x1 = (float) Math.cos(p) * size, y1 = sin(p) * size * 0.5f;
            float x2 = (float) Math.cos(q) * size, y2 = sin(q) * size * 0.5f;
            quad(depth, az, el, center, az, el, center,
                    az + wide(el, x1 * c - y1 * s), el + x1 * s + y1 * c, edge,
                    az + wide(el, x2 * c - y2 * s), el + x2 * s + y2 * c, edge);
        }
    }

    /** Пузырёк: светящийся ободок и блик. */
    private static void bubble(float depth, float az, float el, float size, int rgb, float alpha) {
        int rim = argb(rgb, alpha * 0.85f), clear = argb(rgb, 0);
        float w = wide(el, size);
        for (int i = 0; i < 16; i++) {
            float p = i * 6.28318f / 16, q = (i + 1) * 6.28318f / 16;
            float cp = (float) Math.cos(p), sp = sin(p), cq = (float) Math.cos(q), sq = sin(q);
            quad(depth, az + w * 0.45f * cp, el + size * 0.45f * sp, clear, az + w * cp, el + size * sp, rim,
                    az + w * cq, el + size * sq, rim, az + w * 0.45f * cq, el + size * 0.45f * sq, clear);
            quad(depth, az + w * cp, el + size * sp, rim, az + w * 1.35f * cp, el + size * 1.35f * sp, clear,
                    az + w * 1.35f * cq, el + size * 1.35f * sq, clear, az + w * cq, el + size * sq, rim);
        }
        glow(depth - 0.001f, az - w * 0.3f, el + size * 0.35f, size * 0.3f, 0xFFFFFF, alpha, 8);
    }

    private static void quad(float depth, float a1, float e1, int c1, float a2, float e2, int c2,
                             float a3, float e3, int c3, float a4, float e4, int c4) {
        vertex(depth, a1, e1, c1); vertex(depth, a2, e2, c2); vertex(depth, a3, e3, c3); vertex(depth, a4, e4, c4);
        // вторая сторона, как в Shapes
        vertex(depth, a4, e4, c4); vertex(depth, a3, e3, c3); vertex(depth, a2, e2, c2); vertex(depth, a1, e1, c1);
    }

    private static void vertex(float depth, float az, float el, int color) {
        double r = radius * depth, flat = Math.cos(el) * r;
        mesh.raw((float) (Math.cos(az) * flat), (float) (Math.sin(el) * r), (float) (Math.sin(az) * flat), color);
    }
}
