package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Крылья, нимб, круги на воде и следы на снегу. */
final class Cosmetics {
    private static final String[] WINGS = {"ангел", "демон", "бабочка", "дракон", "фея", "клинки", "кристалл", "пламя"};
    private static final String[] HALOS = {"кольцо", "комета", "гироскоп", "лента", "аврора", "лотос", "созвездие", "плетение"};
    private static final String[] RIPPLES = {"круг", "тройной", "квадрат", "звезда", "шестиугольник"};
    private static final String[] STEPS = {"ступни", "лапки", "точки", "звёздочки", "сердечки"};

    private record Mark(Vec3 pos, double yaw, long start) {}

    /** Настройки, которые видят другие игроки с этим модом. */
    static final List<String> SHARED = List.of(
            "wings.on", "wings.kind", "wings.size", "wings.speed", "wings.open", "wings.y", "wings.alpha",
            "wings.mode", "wings.r", "wings.g", "wings.b",
            "halo.on", "halo.style", "halo.size", "halo.y", "halo.spin", "halo.bob", "halo.alpha",
            "halo.mode", "halo.r", "halo.g", "halo.b",
            "hat.on", "hat.size", "hat.height", "hat.y", "hat.alpha", "hat.mode", "hat.r", "hat.g", "hat.b",
            "neon.mode", "neon.r", "neon.g", "neon.b");

    private static final List<Mark> ripples = new ArrayList<>();
    private static final List<Mark> steps = new ArrayList<>();
    private static Object world;
    private static int ticks;
    private static boolean leftFoot;

    static void setup() {
        S.module(1, "Крылья", "Видны от 3-го лица", -1, "wings.on");
        S.group("Основное", true);
        S.flag("wings.on", "Крылья", false);
        S.pick("wings.kind", "Вид", 0, WINGS);
        S.num("wings.size", "Размер", 1, 0.5f, 2, 0.05f);
        S.num("wings.speed", "Скорость взмаха", 1, 0, 4, 0.1f);
        S.num("wings.open", "Раскрытие", 35, 0, 80, 5);
        S.num("wings.y", "Высота", 0, -0.4f, 0.4f, 0.02f);
        S.num("wings.alpha", "Яркость", 150, 40, 255, 5);
        S.group("Цвет", false);
        S.color("wings", 0);

        S.module(1, "Нимб", "Виден от 3-го лица", -1, "halo.on");
        S.group("Основное", true);
        S.flag("halo.on", "Нимб", false);
        S.pick("halo.style", "Вид", 0, HALOS);
        S.num("halo.size", "Радиус", 0.35f, 0.2f, 0.8f, 0.02f);
        S.num("halo.y", "Высота", 0.25f, 0, 0.8f, 0.02f);
        S.num("halo.spin", "Вращение", 1, -4, 4, 0.25f);
        S.num("halo.bob", "Покачивание", 0.03f, 0, 0.12f, 0.01f);
        S.num("halo.alpha", "Яркость", 220, 40, 255, 5);
        S.group("Цвет", false);
        S.color("halo", 0);

        S.module(1, "Китайская шляпа", "Видна от 3-го лица", -1, "hat.on");
        S.group("Основное", true);
        S.flag("hat.on", "Шляпа", false);
        S.num("hat.size", "Ширина", 0.6f, 0.3f, 1.2f, 0.05f);
        S.num("hat.height", "Высота конуса", 0.3f, 0.1f, 0.7f, 0.02f);
        S.num("hat.y", "Посадка", -0.02f, -0.3f, 0.5f, 0.02f);
        S.num("hat.alpha", "Яркость", 220, 40, 255, 5);
        S.group("Цвет", false);
        S.color("hat", 0);

        S.module(3, "Круги на воде", "Когда ты в воде", -1, "water.on");
        S.group("Основное", true);
        S.flag("water.on", "Круги", true);
        S.pick("water.kind", "Вид", 0, RIPPLES);
        S.num("water.size", "Радиус", 1.6f, 0.5f, 4, 0.1f);
        S.num("water.time", "Время (сек)", 1.2f, 0.4f, 3, 0.1f);
        S.num("water.rate", "Частота (тики)", 7, 3, 20, 1);
        S.group("Цвет", false);
        S.color("water", 0);

        S.module(3, "Следы на снегу", "Остаются за тобой", -1, "steps.on");
        S.group("Основное", true);
        S.flag("steps.on", "Следы", true);
        S.pick("steps.kind", "Вид", 0, STEPS);
        S.num("steps.size", "Размер", 1, 0.5f, 2, 0.1f);
        S.num("steps.time", "Время (сек)", 8, 2, 30, 1);
        S.num("steps.alpha", "Яркость", 150, 40, 255, 5);
        S.group("Цвет", false);
        S.color("steps", 0);
    }

    // ---------- что происходит под ногами ----------

    static void tick(Minecraft client) {
        var player = client.player;
        var level = client.level;
        if (player == null || level == null || client.isPaused()) return;
        if (world != level) {
            world = level;
            ripples.clear();
            steps.clear();
        }
        ticks++;
        long now = System.currentTimeMillis();

        if (S.on("water.on") && player.isInWater() && !player.isUnderWater() && ticks % S.i("water.rate") == 0) {
            // поднимаемся до верхнего блока воды, чтобы круг лёг на поверхность
            BlockPos pos = player.blockPosition();
            if (!level.getFluidState(pos.above()).isEmpty()) pos = pos.above();
            var fluid = level.getFluidState(pos);
            if (!fluid.isEmpty()) {
                double y = pos.getY() + fluid.getHeight(level, pos) + 0.02;
                ripples.add(new Mark(new Vec3(player.getX(), y, player.getZ()), 0, now));
            }
        }

        if (S.on("steps.on") && player.onGround()) {
            BlockPos feet = player.blockPosition();
            boolean layer = level.getBlockState(feet).is(Blocks.SNOW);
            if (layer || level.getBlockState(feet.below()).is(Blocks.SNOW_BLOCK)) {
                Vec3 here = player.position();
                if (steps.isEmpty() || steps.getLast().pos().distanceToSqr(here) > 0.4) {
                    double yaw = Math.toRadians(player.getYRot());
                    double side = leftFoot ? 0.16 : -0.16;
                    leftFoot = !leftFoot;
                    // у слоя снега картинка на один слой выше, чем опора под ногами
                    Vec3 pos = here.add(Math.cos(yaw) * side, layer ? 0.135 : 0.01, Math.sin(yaw) * side);
                    steps.add(new Mark(pos, yaw, now));
                }
            }
        }

        ripples.removeIf(m -> now - m.start() > S.f("water.time") * 1000);
        steps.removeIf(m -> now - m.start() > S.f("steps.time") * 1000);
    }

    // ---------- отрисовка ----------

    static void draw(Shapes.Mesh mesh, float partial) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || world != client.level) return;
        long now = System.currentTimeMillis();

        if (S.on("water.on")) {
            for (Mark m : ripples) {
                float t = (now - m.start()) / (S.f("water.time") * 1000);
                if (t > 1) continue;
                double r = 0.2 + t * S.f("water.size");
                int color = argb("water", (1 - t) * 190);
                switch (S.i("water.kind")) {
                    case 1 -> {
                        for (int i = 0; i < 3; i++) outline(mesh, m.pos(), r * (1 - i * 0.25), 32, 0, 0.025, color);
                    }
                    case 2 -> outline(mesh, m.pos(), r, 4, Math.PI / 4, 0.03, color);
                    case 3 -> outline(mesh, m.pos(), r, 5, t * 2, 0.03, color, 2);
                    case 4 -> outline(mesh, m.pos(), r, 6, t, 0.03, color);
                    default -> outline(mesh, m.pos(), r, 32, 0, 0.03, color);
                }
            }
        }

        if (S.on("steps.on")) {
            for (Mark m : steps) {
                float t = (now - m.start()) / (S.f("steps.time") * 1000);
                if (t > 1) continue;
                footprint(mesh, m, argb("steps", (1 - t * t) * S.i("steps.alpha")));
            }
        }

        if (!client.options.getCameraType().isFirstPerson()) wear(mesh, player, partial, now);
        // манекен носит мою косметику, чтобы можно было рассмотреть
        if (Fake.body() != null) wear(mesh, Fake.body(), partial, now);
        for (var other : client.level.players()) {
            var looks = Sync.OTHERS.get(other.getUUID());
            if (other == player || looks == null || other.distanceToSqr(player) > 64 * 64) continue;
            // на время отрисовки подставляем настройки другого игрока
            var mine = new java.util.HashMap<String, Float>();
            for (String key : SHARED) {
                mine.put(key, S.f(key));
                S.set(key, looks.getOrDefault(key, S.ALL.get(key).def));
            }
            wear(mesh, other, partial, now);
            mine.forEach(S::set);
        }
    }

    private static void wear(Shapes.Mesh mesh, Player player, float partial, long now) {
        if (player.isInvisible()) return;
        if (S.on("hat.on") && !player.isFallFlying() && !player.isVisuallySwimming()) {
            Neon.hat(player.getPosition(partial).add(0, player.getBbHeight() + S.f("hat.y"), 0),
                    S.f("hat.size"), S.f("hat.height"), now);
        }
        if (S.on("wings.on") && !player.isFallFlying() && !player.isVisuallySwimming()) {
            double yaw = Math.toRadians(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot));
            Vec3 back = new Vec3(Math.sin(yaw), 0, -Math.cos(yaw));
            Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            double height = (player.isCrouching() ? 0.95 : 1.25) + S.f("wings.y");
            Vec3 root = player.getPosition(partial).add(back.scale(0.18)).add(0, height, 0);
            double flap = Math.toRadians(S.f("wings.open")
                    + Math.sin(now % 1000000L / 250.0 * S.f("wings.speed")) * (S.f("wings.speed") > 0 ? 18 : 0));
            for (int side = -1; side <= 1; side += 2) {
                Vec3 out = right.scale(side * Math.cos(flap)).add(back.scale(Math.sin(flap)));
                wing(mesh, root.add(right.scale(side * 0.06)), out, S.i("wings.kind"), S.f("wings.size"), now);
            }
        }
        if (S.on("halo.on")) {
            double time = now % 1000000L / 1000.0;
            Vec3 center = player.getPosition(partial)
                    .add(0, player.getBbHeight() + S.f("halo.y") + Math.sin(time * 2) * S.f("halo.bob"), 0);
            halo(mesh, center, S.i("halo.style"), S.f("halo.size"), time * S.f("halo.spin"));
        }
    }

    private static int argb(String prefix, float alpha) {
        return (int) Math.clamp(alpha, 0f, 255f) << 24 | S.rgb(prefix, 0);
    }

    /** Точка крыла: u в сторону от спины, v вверх. */
    private static Vec3 at(Vec3 root, Vec3 out, double size, double u, double v) {
        return root.add(out.scale(u * size)).add(0, v * size, 0);
    }

    /** Крыло из перепонки: веер от корня по точкам контура плюс яркая кромка. */
    private static void membrane(Shapes.Mesh mesh, Vec3 root, Vec3 out, double size, double[][] edge, int alpha) {
        int fill = argb("wings", alpha * 0.6f), rim = argb("wings", alpha);
        for (int i = 0; i + 1 < edge.length; i++) {
            Vec3 a = at(root, out, size, edge[i][0], edge[i][1]);
            Vec3 b = at(root, out, size, edge[i + 1][0], edge[i + 1][1]);
            mesh.tint(root, a, b, root, fill);
            line(mesh, a, b, 0.012, rim);
        }
        for (int i = 1; i < edge.length; i += 2) line(mesh, root, at(root, out, size, edge[i][0], edge[i][1]), 0.008, rim);
    }

    /** Перо или лезвие: вытянутый ромб от точки a к точке b. */
    private static void blade(Shapes.Mesh mesh, Vec3 a, Vec3 b, double wide, int color) {
        Vec3 mid = a.add(b.subtract(a).scale(0.4));
        mesh.tint(a, mid.add(0, wide, 0), b, mid.add(0, -wide, 0), color);
    }

    private static void wing(Shapes.Mesh mesh, Vec3 root, Vec3 out, int kind, double size, long now) {
        int alpha = S.i("wings.alpha");
        switch (kind) {
            case 1 -> membrane(mesh, root, out, size, new double[][]{{0.15, 0.35}, {0.55, 0.75}, {1.15, 0.6},
                    {0.85, 0.3}, {1.0, -0.05}, {0.65, 0.05}, {0.6, -0.35}, {0.35, -0.1}, {0.15, -0.35}}, alpha);
            case 2 -> {
                membrane(mesh, root, out, size, new double[][]{{0.1, 0.3}, {0.45, 0.8}, {0.9, 0.85}, {1.05, 0.55},
                        {0.85, 0.2}, {0.15, 0.02}}, alpha);
                membrane(mesh, root, out, size, new double[][]{{0.15, -0.02}, {0.7, -0.05}, {0.75, -0.4},
                        {0.5, -0.65}, {0.22, -0.5}, {0.06, -0.15}}, alpha);
            }
            case 3 -> membrane(mesh, root, out, size, new double[][]{{0.2, 0.5}, {0.6, 0.95}, {0.75, 0.6}, {1.45, 0.75},
                    {1.05, 0.35}, {1.35, 0.0}, {0.9, 0.05}, {0.95, -0.45}, {0.55, -0.15}, {0.4, -0.6}, {0.1, -0.2}}, alpha);
            case 4 -> {
                membrane(mesh, root, out, size, new double[][]{{0.2, 0.35}, {0.65, 0.8}, {0.95, 0.9}, {0.8, 0.55},
                        {0.15, 0.08}}, alpha / 2);
                membrane(mesh, root, out, size, new double[][]{{0.2, 0.0}, {0.75, -0.15}, {0.85, -0.45},
                        {0.5, -0.4}, {0.1, -0.08}}, alpha / 2);
            }
            case 5 -> {
                for (int i = 0; i < 5; i++) {
                    double angle = Math.toRadians(55 - i * 27), bob = Math.sin(now % 1000000L / 300.0 + i) * 0.04;
                    double cos = Math.cos(angle), sin = Math.sin(angle);
                    blade(mesh, at(root, out, size, 0.3 * cos, 0.3 * sin + bob), at(root, out, size, 1.15 * cos, 1.15 * sin + bob),
                            0.055 * size, argb("wings", alpha));
                }
            }
            case 6 -> {
                double[][] gems = {{0.35, 0.3, 0.14}, {0.7, 0.55, 0.2}, {1.1, 0.7, 0.14}, {0.65, 0.12, 0.13}, {0.5, -0.2, 0.1}};
                for (int i = 0; i < gems.length; i++) {
                    double u = gems[i][0], v = gems[i][1] + Math.sin(now % 1000000L / 400.0 + i) * 0.04, r = gems[i][2];
                    Vec3 top = at(root, out, size, u, v + r), bottom = at(root, out, size, u, v - r);
                    Vec3 in = at(root, out, size, u - r * 0.5, v), far = at(root, out, size, u + r * 0.5, v);
                    mesh.tint(top, far, bottom, in, argb("wings", alpha * 0.75f));
                    line(mesh, top, bottom, 0.008, argb("wings", alpha));
                }
            }
            default -> {
                // перья: у пламени они ещё и колышутся
                for (int row = 0; row < 2; row++) {
                    for (int i = 0; i < 8; i++) {
                        double u = 0.15 + i * 0.13, top = 0.25 + Math.sin(i / 7.0 * Math.PI * 0.75) * 0.5 - row * 0.12;
                        double flick = kind == 7 ? Math.sin(now % 1000000L / 110.0 + i * 1.7 + row) * 0.09 : 0;
                        double length = (0.35 + i * 0.07) * (row == 0 ? 1 : 0.65);
                        blade(mesh, at(root, out, size, u * 0.75, top),
                                at(root, out, size, u + 0.18, (kind == 7 ? top + length : top - length) + flick),
                                0.06 * size, argb("wings", alpha * (row == 0 ? 0.8f : 1)));
                    }
                }
                line(mesh, root, at(root, out, size, 0.6, 0.72), 0.02, argb("wings", alpha));
                line(mesh, at(root, out, size, 0.6, 0.72), at(root, out, size, 1.15, 0.5), 0.015, argb("wings", alpha));
            }
        }
    }

    private static void line(Shapes.Mesh mesh, Vec3 a, Vec3 b, double wide, int color) {
        mesh.tint(a.add(0, -wide, 0), a.add(0, wide, 0), b.add(0, wide, 0), b.add(0, -wide, 0), color);
        mesh.tint(a.add(-wide, 0, 0), a.add(wide, 0, 0), b.add(wide, 0, 0), b.add(-wide, 0, 0), color);
    }

    private static Vec3 around(Vec3 c, double angle, double r) {
        return c.add(Math.cos(angle) * r, 0, Math.sin(angle) * r);
    }

    private static void outline(Shapes.Mesh mesh, Vec3 c, double r, int points, double turn, double wide, int color) {
        outline(mesh, c, r, points, turn, wide, color, 1);
    }

    /** Плоский многоугольник; skip = 2 даёт звезду. */
    private static void outline(Shapes.Mesh mesh, Vec3 c, double r, int points, double turn, double wide,
                                int color, int skip) {
        for (int i = 0; i < points; i++) {
            double a = turn + Math.PI * 2 * i * skip / points, b = turn + Math.PI * 2 * (i + 1) * skip / points;
            Neon.stroke(around(c, a, r), around(c, b, r), wide * 0.6, (color >>> 24) / 190f, 0);
        }
    }

    /** Точка на окружности вокруг центра нимба. */
    private static Vec3 p(Vec3 c, double a, double r, double y) {
        return c.add(Math.cos(a) * r, y, Math.sin(a) * r);
    }

    private static int shade(float offset, double strength) {
        return (int) Math.clamp(S.i("halo.alpha") * strength, 0, 255) << 24 | S.rgb("halo", offset);
    }

    private static void ribbon(Shapes.Mesh mesh, Vec3 a, Vec3 b, double w, float offset, double strength) {
        int color = shade(offset, strength);
        mesh.tint(a.add(0, -w, 0), a.add(0, w, 0), b.add(0, w, 0), b.add(0, -w, 0), color);
        double dx = b.x - a.x, dz = b.z - a.z, n = Math.max(1e-6, Math.hypot(dx, dz));
        Vec3 side = new Vec3(-dz / n * w, 0, dx / n * w);
        mesh.tint(a.add(side), a.subtract(side), b.subtract(side), b.add(side), color);
    }

    private static void gem(Shapes.Mesh mesh, Vec3 c, double size, float offset, double strength) {
        Vec3 top = c.add(0, size * 1.5, 0), bottom = c.add(0, -size * 1.5, 0);
        Vec3[] side = {c.add(size, 0, 0), c.add(0, 0, size), c.add(-size, 0, 0), c.add(0, 0, -size)};
        for (int i = 0; i < 4; i++) {
            mesh.tint(top, side[i], side[(i + 1) % 4], top, shade(offset, strength));
            mesh.tint(bottom, side[i], side[(i + 1) % 4], bottom, shade(offset, strength * 0.7));
        }
    }

    private static Vec3 ring3d(Vec3 c, double a, double r, double tilt, double spin) {
        double x = Math.cos(a) * r, z = Math.sin(a) * r;
        double y = -z * Math.sin(tilt), flat = z * Math.cos(tilt);
        return c.add(x * Math.cos(spin) - flat * Math.sin(spin), y, x * Math.sin(spin) + flat * Math.cos(spin));
    }

    private static Vec3 twisted(Vec3 c, double a, double r, double t, int side) {
        double twist = a * 1.5 + t * 1.5, w = 0.07 * side;
        return p(c, a, r + Math.cos(twist) * w, Math.sin(twist) * w);
    }

    private static double flame(double a, double t) {
        return 0.10 + 0.06 * Math.sin(a * 3 + t * 2) + 0.035 * Math.sin(a * 7 - t * 3);
    }

    private static void halo(Shapes.Mesh mesh, Vec3 c, int kind, double r, double t) {
        double tau = Math.PI * 2;
        switch (kind) {
            case 1 -> {
                for (int i = 0; i < 48; i++) ribbon(mesh, p(c, i * tau / 48, r, 0), p(c, (i + 1) * tau / 48, r, 0), 0.004, 0, 0.18);
                for (int k = 0; k < 2; k++) {
                    double head = t * 2.2 + k * Math.PI;
                    for (int i = 0; i < 34; i++) {
                        double a = head - i * 0.07, f = 1 - i / 34.0;
                        ribbon(mesh, p(c, a, r, Math.sin(a * 2) * 0.03), p(c, a - 0.08, r, Math.sin((a - 0.08) * 2) * 0.03),
                                0.028 * f * f + 0.002, k * 0.5f + i / 90f, f);
                    }
                    gem(mesh, p(c, head, r, Math.sin(head * 2) * 0.03), 0.028, k * 0.5f, 1);
                }
            }
            case 2 -> {
                double[][] rings = {{0.25, 0.9}, {0.75, -1.3}, {1.25, 1.8}};
                for (int n = 0; n < 3; n++) {
                    double rr = r * (1 - n * 0.2), tilt = rings[n][0], spin = t * rings[n][1];
                    for (int i = 0; i < 40; i++) {
                        ribbon(mesh, ring3d(c, i * tau / 40, rr, tilt, spin), ring3d(c, (i + 1) * tau / 40, rr, tilt, spin),
                                0.009, n * 0.33f, 0.9);
                    }
                }
                gem(mesh, c, 0.035, 0, 1);
            }
            case 3 -> {
                for (int i = 0; i < 72; i++) {
                    double a = i * tau / 72, b = (i + 1) * tau / 72;
                    Vec3 a1 = twisted(c, a, r, t, -1), a2 = twisted(c, a, r, t, 1);
                    Vec3 b1 = twisted(c, b, r, t, -1), b2 = twisted(c, b, r, t, 1);
                    mesh.tint(a1, a2, b2, b1, shade(i / 144f, 0.55));
                    ribbon(mesh, a2, b2, 0.005, 0.5f, 1);
                    ribbon(mesh, a1, b1, 0.005, 0, 1);
                }
            }
            case 4 -> {
                double[][] layers = {{0, 0.4, 0.75}, {0.4, 0.7, 0.4}, {0.7, 1, 0.16}};
                for (int i = 0; i < 64; i++) {
                    double a = i * tau / 64, b = (i + 1) * tau / 64;
                    for (double[] l : layers) {
                        mesh.tint(p(c, a, r, flame(a, t) * l[0]), p(c, b, r, flame(b, t) * l[0]),
                                p(c, b, r, flame(b, t) * l[1]), p(c, a, r, flame(a, t) * l[1]),
                                shade(i / 128f + (float) l[1] * 0.3f, l[2]));
                    }
                    ribbon(mesh, p(c, a, r, 0), p(c, b, r, 0), 0.006, 0, 1);
                }
            }
            case 5 -> {
                double open = 0.55 + 0.25 * Math.sin(t * 1.5);
                for (int layer = 0; layer < 2; layer++) {
                    double length = layer == 0 ? 1 : 0.7, lift = layer == 0 ? open * 0.5 : open, y = layer * 0.02;
                    for (int i = 0; i < 8; i++) {
                        double a = i * tau / 8 + layer * Math.PI / 8 + t * 0.25;
                        Vec3 base = p(c, a, r * 0.35, y);
                        Vec3 tip = p(c, a, r * (0.35 + length * 0.75), y + r * lift * length * 0.5);
                        Vec3 left = p(c, a - 0.22, r * (0.35 + length * 0.4), y + r * lift * length * 0.18);
                        Vec3 right = p(c, a + 0.22, r * (0.35 + length * 0.4), y + r * lift * length * 0.18);
                        mesh.tint(base, left, tip, right, shade(layer * 0.4f, 0.5));
                        ribbon(mesh, base, left, 0.004, layer * 0.4f, 0.95);
                        ribbon(mesh, left, tip, 0.004, layer * 0.4f, 0.95);
                        ribbon(mesh, tip, right, 0.004, layer * 0.4f, 0.95);
                        ribbon(mesh, right, base, 0.004, layer * 0.4f, 0.95);
                    }
                }
                gem(mesh, c.add(0, 0.05, 0), 0.03, 0.2f, 1);
            }
            case 6 -> {
                Vec3[] stars = new Vec3[7];
                for (int i = 0; i < 7; i++) {
                    stars[i] = p(c, i * tau / 7 + t * 0.4, r * (i % 2 == 1 ? 1 : 0.82), 0.07 * Math.sin(i * 2.4 + t * 1.3));
                }
                for (int i = 0; i < 7; i++) {
                    ribbon(mesh, stars[i], stars[(i + 1) % 7], 0.0025, i / 14f, 0.45);
                    double twinkle = 0.5 + 0.5 * Math.sin(t * 3 + i * 1.9);
                    gem(mesh, stars[i], 0.018 + 0.02 * twinkle, i / 14f, 0.55 + 0.45 * twinkle);
                }
            }
            case 7 -> {
                for (int strand = 0; strand < 3; strand++) {
                    Vec3 last = null;
                    for (int i = 0; i <= 90; i++) {
                        double a = i * tau / 90, phase = a * 5 + strand * tau / 3 + t * 2;
                        Vec3 next = p(c, a, r + 0.055 * Math.cos(phase), 0.055 * Math.sin(phase));
                        if (last != null) ribbon(mesh, last, next, 0.008, strand * 0.33f, 0.95);
                        last = next;
                    }
                }
            }
            default -> {
                for (int i = 0; i < 48; i++) {
                    Vec3 a = p(c, i * tau / 48, r, 0), b = p(c, (i + 1) * tau / 48, r, 0);
                    Neon.stroke(a, b, 0.018, S.i("halo.alpha") / 255f, i / 96f);
                }
            }
        }
    }

    private static void footprint(Shapes.Mesh mesh, Mark m, int color) {
        double size = S.f("steps.size");
        Vec3 forward = new Vec3(-Math.sin(m.yaw()), 0, Math.cos(m.yaw())).scale(size);
        Vec3 right = new Vec3(-Math.cos(m.yaw()), 0, -Math.sin(m.yaw())).scale(size);
        Vec3 c = m.pos();
        switch (S.i("steps.kind")) {
            case 1 -> {
                oval(mesh, c, forward, right, 0.06, 0.07, color);
                for (int i = -1; i <= 1; i++) {
                    oval(mesh, c.add(forward.scale(0.1 - Math.abs(i) * 0.02)).add(right.scale(i * 0.065)),
                            forward, right, 0.028, 0.025, color);
                }
            }
            case 2 -> oval(mesh, c, forward, right, 0.06, 0.06, color);
            case 3 -> outline(mesh, c, 0.11 * size, 5, m.yaw(), 0.012, color, 2);
            case 4 -> {
                Vec3 tip = c.add(forward.scale(-0.1));
                for (int side = -1; side <= 1; side += 2) {
                    mesh.tint(tip, c.add(right.scale(side * 0.1)).add(forward.scale(0.02)),
                            c.add(right.scale(side * 0.05)).add(forward.scale(0.09)), c.add(forward.scale(0.04)), color);
                }
            }
            default -> {
                oval(mesh, c.add(forward.scale(0.05)), forward, right, 0.09, 0.06, color);
                oval(mesh, c.add(forward.scale(-0.1)), forward, right, 0.045, 0.045, color);
            }
        }
    }

    private static void oval(Shapes.Mesh mesh, Vec3 c, Vec3 forward, Vec3 right, double along, double across, int color) {
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * i / 5, b = Math.PI * (i + 1) / 5;
            mesh.tint(c, c.add(forward.scale(Math.cos(a) * along)).add(right.scale(Math.sin(a) * across)),
                    c.add(forward.scale(Math.cos(b) * along)).add(right.scale(Math.sin(b) * across)), c, color);
        }
    }
}
