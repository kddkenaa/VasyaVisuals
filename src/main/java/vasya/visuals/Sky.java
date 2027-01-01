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
        float[] levels = {-1.57f, -0.6f, -0.2f, 0, 0.12f, 0.28f, 0.5f, 0.8f, 1.15f, 1.5708f};
        for (int j = 0; j + 1 < levels.length; j++) {
            int low = mix(gradient(a, levels[j]), gradient(b, levels[j]), k);
            int high = mix(gradient(a, levels[j + 1]), gradient(b, levels[j + 1]), k);
            for (int i = 0; i < 48; i++) {
                float from = i * 6.28318f / 48, to = (i + 1) * 6.28318f / 48;
                quad(1, from, levels[j], 0xFF000000 | low, to, levels[j], 0xFF000000 | low,
                        to, levels[j + 1], 0xFF000000 | high, from, levels[j + 1], 0xFF000000 | high);
            }
        }
    }

    private static int gradient(Preset p, float elevation) {
        if (elevation <= 0) return p.horizon();
        if (elevation < 0.4f) return mix(p.horizon(), p.mid(), elevation / 0.4f);
        return mix(p.mid(), p.top(), Math.min(1, (elevation - 0.4f) / 0.8f));
    }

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
                disc(0.93f, az, el, 0.32f + 0.05f * sin(time * 0.4f + i), i % 2 == 0 ? accent : 0xB050C8, 0.28f);
            }
        }
        if ((f & AURORA) != 0) aurora(accent);
        if ((f & STARS) != 0) {
            Random r = new Random(7);
            int count = S.i("sky.stars");
            for (int i = 0; i < count; i++) {
                float az = r.nextFloat() * 6.283f + time * 0.004f, el = 0.05f + r.nextFloat() * 1.45f;
                float twinkle = 0.55f + 0.45f * sin(time * (1 + r.nextFloat() * 2) + i);
                dot(0.91f, az, el, 0.002f + r.nextFloat() * 0.003f, argb(0xFFFFFF, twinkle));
            }
        }
        if ((f & MOON) != 0) {
            float pulse = 0.85f + 0.15f * sin(time * 1.5f);
            disc(0.89f, 0.6f, 0.65f, 0.2f * pulse, accent, 0.55f);
            solid(0.87f, 0.6f, 0.65f, 0.085f, argb(accent, 1), argb(accent, 1));
        }
        if ((f & SUN) != 0) {
            disc(0.89f, 3.14159f, 0.1f, 0.5f, 0xFF5FA8, 0.5f);
            solid(0.87f, 3.14159f, 0.1f, 0.22f, argb(0xFF8A4C, 1), argb(0xFFF08A, 1));
        }
        if ((f & RINGS) != 0) {
            for (int i = 0; i < 3; i++) {
                float el = 0.35f + i * 0.28f + 0.04f * sin(time * 0.8f + i * 2);
                float glow = 0.25f + 0.2f * sin(time * 2 + i * 1.7f);
                for (int s = 0; s < 48; s++) {
                    float from = s * 6.28318f / 48, to = (s + 1) * 6.28318f / 48;
                    quad(0.9f, from, el, argb(accent, glow), to, el, argb(accent, glow),
                            to, el + 0.012f, argb(accent, glow), from, el + 0.012f, argb(accent, glow));
                }
            }
        }
        if ((f & COMETS) != 0) comets(6, 7, 0xFFFFFF);
        if ((f & SHOWER) != 0) {
            comets(36, 3.5f, 0xFFFFFF);
            comets(5, 5, accent);
        }
        if ((f & PETALS) != 0) drift(70, -0.04f, 0.009f, 0xFFF0F6);
        if ((f & SNOW) != 0) drift(180, -0.06f, 0.004f, 0xFFFFFF);
        if ((f & BUBBLES) != 0) drift(90, 0.05f, 0.005f, accent);
        if ((f & FIREFLIES) != 0) {
            Random r = new Random(23);
            for (int i = 0; i < 70; i++) {
                float az = r.nextFloat() * 6.283f + 0.08f * sin(time * 0.6f + i);
                float el = 0.03f + r.nextFloat() * 0.35f + 0.04f * sin(time * 0.9f + i * 3);
                disc(0.86f, az, el, 0.012f, accent, 0.5f + 0.5f * sin(time * 2 + i));
            }
        }
        if ((f & STORM) != 0) storm(accent);
    }

    private static void aurora(int color) {
        for (int layer = 0; layer < 3; layer++) {
            for (int i = 0; i < 64; i++) {
                float a = i * 6.28318f / 64, b = (i + 1) * 6.28318f / 64;
                float lowA = wave(a, layer), lowB = wave(b, layer);
                int c = layer == 1 ? mix(color, 0x3CFFC0, 0.6f) : color;
                int ca = argb(c, glow(a, layer)), cb = argb(c, glow(b, layer)), clear = argb(c, 0);
                // яркая кромка снизу, мягко гаснет вверх
                quad(0.92f - layer * 0.005f, a, lowA, ca, b, lowB, cb, b, lowB + 0.4f, clear, a, lowA + 0.4f, clear);
                quad(0.92f - layer * 0.005f, a, lowA - 0.08f, clear, b, lowB - 0.08f, clear, b, lowB, cb, a, lowA, ca);
            }
        }
    }

    private static float wave(float a, int layer) {
        return 0.28f + layer * 0.17f + 0.09f * sin(3 * a + time * 0.35f + layer * 2) + 0.04f * sin(7 * a - time * 0.6f);
    }

    private static float glow(float a, int layer) {
        return 0.08f + 0.3f * (0.5f + 0.5f * sin(4 * a + time * 0.5f + layer * 2.5f));
    }

    private static void comets(int count, float period, int color) {
        for (int i = 0; i < count; i++) {
            float cycle = time / period + i * 0.6180339f;
            float t = (cycle - (float) Math.floor(cycle)) * 4;
            if (t > 1) continue;
            Random r = new Random((long) Math.floor(cycle) * 341873128712L + i * 132897987541L);
            float az = r.nextFloat() * 6.283f + t * 0.35f, el = 0.35f + r.nextFloat() * 0.8f - t * 0.2f;
            float fade = sin(t * 3.14159f), tailAz = az - 0.14f, tailEl = el + 0.08f;
            int head = argb(color, fade), tail = argb(color, 0);
            quad(0.85f, az, el - 0.004f, head, az, el + 0.004f, head, tailAz, tailEl, tail, tailAz, tailEl, tail);
            disc(0.84f, az, el, 0.016f, color, fade);
        }
    }

    /** Лепестки и снег падают (speed < 0), пузырьки поднимаются. */
    private static void drift(int count, float speed, float size, int color) {
        Random r = new Random(count);
        for (int i = 0; i < count; i++) {
            float az = r.nextFloat() * 6.283f, phase = r.nextFloat(), own = 0.6f + r.nextFloat() * 0.8f;
            float pos = phase + time * speed * own;
            pos -= (float) Math.floor(pos);
            float el = -0.1f + pos * 1.4f;
            dot(0.83f, az + 0.05f * sin(time * own + i), el, size * own, argb(color, 0.9f * sin(pos * 3.14159f)));
        }
    }

    private static void storm(int color) {
        Random r = new Random(11);
        for (int i = 0; i < 24; i++) {
            float az = r.nextFloat() * 6.283f + time * (0.015f + r.nextFloat() * 0.02f);
            disc(0.93f, az, 0.15f + r.nextFloat() * 0.9f, 0.2f + r.nextFloat() * 0.2f, i % 2 == 0 ? 0x0E1016 : 0x606678, 0.55f);
        }
        float cycle = time / 5;
        float t = (cycle - (float) Math.floor(cycle)) * 5;
        if (t > 0.35f) return;
        Random bolt = new Random((long) Math.floor(cycle));
        float flash = 1 - t / 0.35f, az = bolt.nextFloat() * 6.283f, el = 0.8f;
        disc(0.88f, az, 0.5f, 0.6f, color, 0.5f * flash);
        while (el > 0.02f) {
            float nextAz = az + (bolt.nextFloat() - 0.5f) * 0.12f, nextEl = el - 0.1f;
            int c = argb(0xFFFFFF, flash);
            quad(0.86f, az - 0.005f, el, c, az + 0.005f, el, c, nextAz + 0.005f, nextEl, c, nextAz - 0.005f, nextEl, c);
            az = nextAz;
            el = nextEl;
        }
    }

    // ---------- примитивы на куполе: az по кругу, el вверх (радианы) ----------

    private static float sin(float x) { return (float) Math.sin(x); }

    private static int argb(int rgb, float alpha) {
        return (int) (Math.clamp(alpha * opacity, 0f, 1f) * 255) << 24 | rgb;
    }

    private static void dot(float depth, float az, float el, float size, int c) {
        float wide = size / Math.max(0.2f, (float) Math.cos(el));
        quad(depth, az - wide, el, c, az, el - size, c, az + wide, el, c, az, el + size, c);
    }

    /** Мягкое свечение: яркий центр, прозрачный край. */
    private static void disc(float depth, float az, float el, float size, int rgb, float alpha) {
        int center = argb(rgb, alpha), edge = argb(rgb, 0);
        fan(depth, az, el, size, center, edge, edge);
    }

    /** Плотный круг (луна, солнце) с градиентом снизу вверх. */
    private static void solid(float depth, float az, float el, float size, int bottom, int top) {
        fan(depth, az, el, size, mixArgb(bottom, top, 0.5f), bottom, top);
    }

    private static int mixArgb(int a, int b, float k) {
        return a & 0xFF000000 | mix(a, b, k);
    }

    private static void fan(float depth, float az, float el, float size, int center, int bottom, int top) {
        float wide = size / Math.max(0.2f, (float) Math.cos(el));
        for (int i = 0; i < 24; i++) {
            float p = i * 6.28318f / 24, q = (i + 1) * 6.28318f / 24;
            quad(depth, az, el, center, az, el, center,
                    az + wide * (float) Math.cos(p), el + size * sin(p), mixArgb(bottom, top, (sin(p) + 1) / 2),
                    az + wide * (float) Math.cos(q), el + size * sin(q), mixArgb(bottom, top, (sin(q) + 1) / 2));
        }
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
