package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Все эффекты мода: мягкое неоновое свечение из геометрии, без частиц Minecraft. */
final class Neon {
    private static final int HIT = 0, KILL = 1, JUMP = 2;

    private record Fx(int type, Vec3 pos, long start) {}

    private record Point(Vec3 pos, long time) {}

    private static final List<Fx> FX = new ArrayList<>();
    private static final List<Point> TRAIL = new ArrayList<>();
    private static Object world;
    private static long previewAt;

    private static Shapes.Mesh mesh;
    private static Vec3 camera;

    // ---------- настройки ----------

    private static final String[] ON_TARGET = {"уголки", "призраки", "всё вместе"};

    static void setup() {
        S.module(1, "Наведение", "Эффект на цели", Config.ESP, null);
        S.group("Вид", true);
        S.who("esp");
        S.pick("aim.style", "Стиль", 0, ON_TARGET);
        S.num("aim.size", "Размер", 1, 0.5f, 2, 0.05f);
        S.num("aim.speed", "Скорость", 1, -3, 3, 0.1f);
        S.group("Призраки", false);
        ghostOptions("aim");

        S.module(1, "Призраки вокруг", "Летают вокруг тебя", -1, "orbit.on");
        S.group("Вид", true);
        S.flag("orbit.on", "Летают вокруг меня", false);
        S.num("orbit.radius", "Радиус", 0.7f, 0.4f, 2, 0.05f);
        S.num("orbit.speed", "Скорость", 1, -3, 3, 0.1f);
        S.group("Призраки", true);
        ghostOptions("orbit");

        S.module(1, "Удар", "Неоновая вспышка", Config.BURST, null);
        S.group("Вид", true);
        S.who("hit");
        S.pick("hit.style", "Стиль", 0, "разрез", "уголки", "кольцо");
        S.num("hit.size", "Размер", 1, 0.4f, 2.5f, 0.05f);
        S.num("hit.time", "Время (сек)", 0.35f, 0.15f, 1.5f, 0.05f);

        S.module(1, "Убийство", "Призраки взлетают", Config.KILL, null);
        S.group("Вид", true);
        S.who("kill");
        S.num("kill.size", "Размер", 1, 0.4f, 2.5f, 0.05f);
        S.num("kill.time", "Время (сек)", 1.4f, 0.5f, 3, 0.1f);
        S.button("▶ Проверить эффект", Effects::test);
        S.group("Звук и экран", false);
        S.pick("kill.sound", "Звук", 1, "нет", "опыт", "уровень", "колокол");
        S.num("kill.volume", "Громкость", 0.6f, 0.1f, 1, 0.1f);
        S.flag("kill.text", "Надпись и серия", true);
        S.num("3d.flash", "Свечение краёв", 90, 0, 220, 10);

        S.module(1, "Прыжок", "Неоновое кольцо", Config.JUMP, null);
        S.group("Вид", true);
        S.num("jump.radius", "Радиус", 1.4f, 0.5f, 4, 0.1f);
        S.num("jump.time", "Время (сек)", 0.7f, 0.3f, 2, 0.1f);

        S.module(1, "Шлейф", "Световая лента", Config.TRAIL, null);
        S.group("Вид", true);
        S.num("trail.time", "Длина (сек)", 0.6f, 0.2f, 2, 0.1f);
        S.num("trail.width", "Толщина", 0.05f, 0.02f, 0.2f, 0.01f);

        S.module(5, "Неон", "Цвет и свечение", -1, null);
        S.group("Цвет", true);
        S.color("neon", 2);
        S.set("neon.r", 255);
        S.set("neon.g", 80);
        S.set("neon.b", 215);
        S.num("neon.glow", "Ширина свечения", 1, 0.4f, 2.5f, 0.05f);
        S.num("neon.alpha", "Яркость", 230, 60, 255, 5);
    }

    private static void ghostOptions(String p) {
        S.num(p + ".count", "Сколько", 3, 1, 6, 1);
        S.num(p + ".tail", "Длина хвоста", 1, 0.3f, 2, 0.05f);
        S.num(p + ".dot", "Толщина", 1, 0.4f, 2.5f, 0.05f);
    }

    // ---------- события ----------

    static void hit(double x, double y, double z) {
        FX.add(new Fx(HIT, new Vec3(x, y, z), System.currentTimeMillis()));
    }

    static void kill(double x, double y, double z) {
        FX.add(new Fx(KILL, new Vec3(x, y, z), System.currentTimeMillis()));
    }

    static void jump(double x, double y, double z) {
        FX.add(new Fx(JUMP, new Vec3(x, y, z), System.currentTimeMillis()));
    }

    // ---------- кадр ----------

    static void draw(Shapes.Mesh target, Vec3 eye, float partial) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null) return;
        if (world != client.level) {
            world = client.level;
            FX.clear();
            TRAIL.clear();
            LOCKS.clear();
            lastAim = null;
        }
        begin(target, eye);
        long now = System.currentTimeMillis();
        preview(client, now);

        FX.removeIf(f -> now - f.start() >= life(f.type()));
        for (var f : FX) {
            float t = (now - f.start()) / life(f.type());
            if (f.type() == HIT) impact(f, t);
            else if (f.type() == KILL) death(f, t);
            else wave(f.pos(), t);
        }

        locks(client, partial, now);
        trail(player.getPosition(partial), now);
    }

    static void begin(Shapes.Mesh target, Vec3 eye) {
        mesh = target;
        camera = eye;
    }

    private static float life(int type) {
        return 1000 * S.f(type == HIT ? "hit.time" : type == KILL ? "kill.time" : "jump.time");
    }

    /** Пока открыты настройки удара, убийства или прыжка, эффект повторяется перед игроком. */
    private static void preview(Minecraft client, long now) {
        if (!(client.gui.screen() instanceof MenuScreen) || MenuScreen.opened == null) return;
        int feature = MenuScreen.opened.feature;
        int type = feature == Config.BURST ? HIT : feature == Config.KILL ? KILL : feature == Config.JUMP ? JUMP : -1;
        if (type < 0 || now - previewAt < life(type) + 250) return;
        previewAt = now;
        var look = client.player.getLookAngle();
        double flat = Math.max(0.01, Math.hypot(look.x, look.z));
        double height = type == HIT ? 1.1 : 0;
        FX.add(new Fx(type, new Vec3(client.player.getX() + look.x / flat * 3.5, client.player.getY() + height,
                client.player.getZ() + look.z / flat * 3.5), now));
    }

    // ---------- свечение ----------

    private static int color(float alpha, float offset, float white) {
        int rgb = S.rgb("neon", offset);
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        r += (int) ((255 - r) * white);
        g += (int) ((255 - g) * white);
        b += (int) ((255 - b) * white);
        return (int) (Math.clamp(alpha, 0f, 1f) * S.i("neon.alpha")) << 24 | r << 16 | g << 8 | b;
    }

    private static void vertex(Vec3 p, int color) {
        mesh.raw((float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z), color);
    }

    /** Четырёхугольник с плавными переходами цвета, виден с двух сторон. */
    private static void quad(Vec3 a, int ca, Vec3 b, int cb, Vec3 c, int cc, Vec3 d, int cd) {
        vertex(a, ca);
        vertex(b, cb);
        vertex(c, cc);
        vertex(d, cd);
        vertex(d, cd);
        vertex(c, cc);
        vertex(b, cb);
        vertex(a, ca);
    }

    /** Направление "вправо" для плоскости, повёрнутой к камере. */
    private static Vec3 right(Vec3 at) {
        Vec3 right = at.subtract(camera).normalize().cross(new Vec3(0, 1, 0));
        return right.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : right.normalize();
    }

    private static Vec3 up(Vec3 at) {
        return right(at).cross(at.subtract(camera).normalize());
    }

    private static double[] local(Vec3 p) {
        return new double[]{p.x - camera.x, p.y - camera.y, p.z - camera.z};
    }

    private static double[] axis(Vec3 v) {
        return new double[]{v.x, v.y, v.z};
    }

    private static void emit(double x, double y, double z, int argb) {
        mesh.raw((float) x, (float) y, (float) z, argb);
    }

    private static double strength(float alpha) {
        return alpha * S.i("neon.alpha") / 255.0;
    }

    /** Огонёк: белое ядро и мягкий цветной ореол. */
    static void orb(Vec3 c, double size, float alpha, float offset) {
        Glow.orb(Neon::emit, local(camera.add(c.subtract(camera).scale(0.998))), axis(right(c)), axis(up(c)), size * 0.8, S.f("neon.glow") * 0.55,
                S.rgb("neon", offset), strength(alpha));
    }

    /** Светящийся отрезок: яркая сердцевина и ореол, который гаснет к краям. */
    static void stroke(Vec3 a, Vec3 b, double width, float alpha, float offset) {
        Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5).subtract(camera));
        if (side.lengthSqr() < 1e-9) return;
        side = side.normalize();
        Vec3 wide = side.scale(width * 3 * S.f("neon.glow")), thin = side.scale(width);
        int mid = color(alpha * 0.6f, offset, 0), none = color(0, offset, 0);
        quad(a, mid, b, mid, b.add(wide), none, a.add(wide), none);
        quad(a, mid, b, mid, b.subtract(wide), none, a.subtract(wide), none);
        int core = color(alpha, offset, 0.75f), rim = color(alpha * 0.7f, offset, 0.15f);
        quad(a, core, b, core, b.add(thin), rim, a.add(thin), rim);
        quad(a, core, b, core, b.subtract(thin), rim, a.subtract(thin), rim);
    }

    private static Vec3 around(Vec3 c, double angle, double r, double y) {
        return c.add(Math.cos(angle) * r, y, Math.sin(angle) * r);
    }

    private static void ring(Vec3 c, double r, double width, float alpha) {
        int steps = 40;
        for (int i = 0; i < steps; i++) {
            stroke(around(c, i * Math.PI * 2 / steps, r, 0), around(c, (i + 1) * Math.PI * 2 / steps, r, 0),
                    width, alpha, 0);
        }
    }

    // ---------- уголки ----------

    /** Четыре уголка квадрата, повёрнутого к камере. scatter 0..1 разносит их в стороны. */
    private static void corners(Vec3 c, double half, double turn, float alpha, double scatter) {
        Vec3 x = right(c), y = up(c);
        double reach = half * (1 + 1.5 * scatter);
        for (int i = 0; i < 4; i++) {
            double a = turn + scatter * 1.6 + i * Math.PI / 2;
            Vec3 u = x.scale(Math.cos(a)).add(y.scale(Math.sin(a)));
            Vec3 v = x.scale(-Math.sin(a)).add(y.scale(Math.cos(a)));
            Vec3 corner = c.add(u.scale(reach)).add(v.scale(reach));
            Glow.corner(Neon::emit, local(corner), axis(u), axis(v), half * 0.55, half * 0.075,
                    S.f("neon.glow"), S.rgb("neon", i * 0.04f), strength(alpha));
        }
    }

    /** Эффект на одной цели; amount растёт при наведении и тает после. */
    private static final class Lock {
        final LivingEntity entity;
        float amount;
        Vec3 pos;

        Lock(LivingEntity entity) {
            this.entity = entity;
        }
    }

    private static final List<Lock> LOCKS = new ArrayList<>();
    private static long lockFrame, aimedAt;
    private static LivingEntity lastAim;

    private static LivingEntity underCrosshair(Minecraft client, long now) {
        if (client.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity living
                && !living.isInvisible() && S.allowed("esp", living)) {
            lastAim = living;
            aimedAt = now;
        }
        // короткая пауза, чтобы эффект не мигал на краю модели
        return now - aimedAt < 120 ? lastAim : null;
    }

    private static void locks(Minecraft client, float partial, long now) {
        float step = Math.min(0.1f, (now - lockFrame) / 1000f);
        lockFrame = now;
        LivingEntity aim = Config.enabled[Config.ESP] ? underCrosshair(client, now) : null;
        if (aim != null && LOCKS.stream().noneMatch(l -> l.entity == aim)) LOCKS.add(new Lock(aim));
        LOCKS.removeIf(l -> {
            boolean held = l.entity == aim && l.entity.isAlive();
            l.amount = Math.clamp(l.amount + (held ? step / 0.25f : -step / 0.45f), 0f, 1f);
            return !held && l.amount <= 0;
        });
        for (Lock l : LOCKS) {
            // у пропавшей цели эффект тает там, где её видели в последний раз
            if (l.entity.isAlive() || l.pos == null) l.pos = l.entity.getPosition(partial);
            lock(l, now);
        }
    }

    private static void lock(Lock l, long now) {
        LivingEntity aim = l.entity;
        double seconds = now % 1000000L / 1000.0;
        float shown = l.amount * l.amount * (3 - 2 * l.amount);
        double scatter = (1 - shown) * (1 - shown * 0.3);
        int style = S.i("aim.style");
        if (style != 1) {
            Vec3 middle = l.pos.add(0, aim.getBbHeight() * 0.55, 0);
            // сдвигаем к камере, чтобы модель не закрывала уголки
            middle = middle.subtract(middle.subtract(camera).normalize().scale(aim.getBbWidth()));
            double half = (aim.getBbWidth() * 0.55 + 0.06) * S.f("aim.size") * (1 + 0.08 * Math.sin(seconds * 4));
            corners(middle, half, seconds * S.f("aim.speed"), shown, scatter);
        }
        if (style != 0) {
            orbit(l.pos.add(0, scatter * 0.8, 0), aim.getBbHeight(), "aim",
                    aim.getBbWidth() * 0.9 * S.f("aim.size") * (1 + 2 * scatter), now, shown);
        }
    }

    // ---------- призраки ----------

    /** Светящиеся шары летают по наклонным орбитам и тянут за собой тающий хвост. */
    static void orbit(Vec3 feet, double height, String p, double radius, long now) {
        orbit(feet, height, p, radius, now, 1);
    }

    private static void orbit(Vec3 feet, double height, String p, double radius, long now, float alpha) {
        double seconds = now % 1000000L / 1000.0 * S.f(p + ".speed") * 3;
        int count = S.i(p + ".count");
        int samples = Math.max(4, (int) (22 * S.f(p + ".tail")));
        double size = 0.045 * S.f(p + ".dot");
        double back = S.f(p + ".speed") < 0 ? -0.065 : 0.065;
        for (int g = 0; g < count; g++) {
            double phase = Math.PI * 2 * g / count;
            double[][] points = new double[samples][];
            Vec3 head = null;
            for (int i = 0; i < samples; i++) {
                double t = seconds - i * back;
                Vec3 at = around(feet, t + phase, radius, height * (0.5 + 0.4 * Math.sin(t * 0.7 + phase * 2)));
                if (i == 0) head = at;
                points[i] = local(at);
            }
            Glow.tail(Neon::emit, points, size, S.f("neon.glow") * 0.8, S.rgb("neon", g * 0.08f), strength(alpha));
            orb(head, size * 1.7, alpha, g * 0.08f);
        }
    }

    // ---------- удар, убийство, прыжок, шлейф ----------

    private static void impact(Fx f, float t) {
        float fade = 1 - t * t;
        double size = S.f("hit.size"), out = 1 - (1 - t) * (1 - t);
        Vec3 c = f.pos().subtract(f.pos().subtract(camera).normalize().scale(0.45));
        Vec3 x = right(c), y = up(c);
        switch (S.i("hit.style")) {
            case 1 -> corners(c, (0.65 - out * 0.35) * size, t * 1.6, fade, 0);
            case 2 -> {
                double r = (0.15 + out * 0.6) * size;
                for (int i = 0; i < 32; i++) {
                    double a = i * Math.PI / 16, b = (i + 1) * Math.PI / 16;
                    stroke(c.add(x.scale(Math.cos(a) * r)).add(y.scale(Math.sin(a) * r)),
                            c.add(x.scale(Math.cos(b) * r)).add(y.scale(Math.sin(b) * r)),
                            0.03 * size * fade, fade, 0);
                }
            }
            default -> {
                // дуга прочерчивается и тает, толще всего в середине
                double turn = (f.start() % 628) / 100.0;
                double head = Math.min(1, t * 2.8), tail = Math.max(0, t * 1.8 - 0.8);
                Vec3 last = null;
                for (int i = 0; i <= 18; i++) {
                    double k = i / 18.0, along = (k - 0.5) * 1.5 * size, bend = (0.25 - along * along * 0.4) * size;
                    Vec3 next = c.add(x.scale(Math.cos(turn) * along - Math.sin(turn) * bend))
                            .add(y.scale(Math.sin(turn) * along + Math.cos(turn) * bend));
                    if (last != null && k >= tail && k <= head) {
                        stroke(last, next, 0.005 + 0.045 * size * Math.sin(k * Math.PI), fade, (float) k * 0.1f);
                    }
                    last = next;
                }
            }
        }
    }

    private static void death(Fx f, float t) {
        double size = S.f("kill.size");
        float fade = t < 0.65f ? 1 : (1 - t) / 0.35f;
        double out = 1 - Math.pow(1 - t, 3);
        ring(f.pos().add(0, 0.06, 0), (0.2 + out * 2.2) * size, 0.04 * (1 - t) + 0.008, 1 - t);
        for (int g = 0; g < 4; g++) {
            double phase = g * Math.PI / 2;
            List<double[]> points = new ArrayList<>();
            Vec3 head = null;
            for (int i = 0; i <= 24; i++) {
                float past = t - i * 0.012f;
                if (past < 0) break;
                double r = (0.9 - past * 0.7) * size;
                Vec3 at = around(f.pos(), phase + past * 11, r, 0.2 + past * past * 3.2 + past * 0.8);
                if (i == 0) head = at;
                points.add(local(at));
            }
            if (head == null) continue;
            if (points.size() > 1) Glow.tail(Neon::emit, points.toArray(new double[0][]), 0.045 * size,
                    S.f("neon.glow") * 0.8, S.rgb("neon", g * 0.08f), strength(fade));
            orb(head, 0.08 * size, fade, g * 0.08f);
        }
        if (t < 0.25f) orb(f.pos().add(0, 1, 0), 0.35 * size * (1 - t * 4), 1 - t * 4, 0);
    }

    private static void wave(Vec3 pos, float t) {
        double out = 1 - (1 - t) * (1 - t);
        ring(pos.add(0, 0.03, 0), 0.25 + out * S.f("jump.radius"), 0.03 * (1 - t) + 0.006, 1 - t);
    }

    private static void trail(Vec3 me, long now) {
        if (!Config.enabled[Config.TRAIL]) {
            TRAIL.clear();
            return;
        }
        if (TRAIL.isEmpty() || TRAIL.getLast().pos().distanceToSqr(me) > 0.02) {
            // после телепорта не тянем ленту через весь мир
            if (!TRAIL.isEmpty() && TRAIL.getLast().pos().distanceToSqr(me) > 16) TRAIL.clear();
            TRAIL.add(new Point(me, now));
        }
        float length = S.f("trail.time") * 1000;
        TRAIL.removeIf(p -> now - p.time() > length);
        for (int i = 1; i < TRAIL.size(); i++) {
            float k = 1 - (now - TRAIL.get(i).time()) / length;
            stroke(TRAIL.get(i - 1).pos().add(0, 0.15, 0), TRAIL.get(i).pos().add(0, 0.15, 0),
                    S.f("trail.width") * k, k, 0);
        }
    }
}
