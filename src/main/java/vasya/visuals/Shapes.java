package vasya.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 3D-эффекты из полупрозрачной светящейся геометрии, без частиц. */
final class Shapes {
    private static final int JUMP = 0, HIT = 1, KILL = 2;
    private static final int SEGMENTS = 48;

    private record Burst(int type, Vec3 pos, double height, long start) {}

    private record Point(Vec3 pos, long time) {}

    private static final List<Burst> bursts = new ArrayList<>();
    private static final List<Point> trail = new ArrayList<>();
    private static Object world;

    static void jump(double x, double y, double z) {
        bursts.add(new Burst(JUMP, new Vec3(x, y, z), 0, System.currentTimeMillis()));
    }

    static void hit(double x, double y, double z) {
        if (S.on("3d.hit")) bursts.add(new Burst(HIT, new Vec3(x, y, z), 0, System.currentTimeMillis()));
    }

    static void kill(double x, double y, double z) {
        bursts.add(new Burst(KILL, new Vec3(x, y, z), S.f("3d.beamHeight"), System.currentTimeMillis()));
    }

    static void draw(LevelRenderContext context) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || client.level == null) return;
        if (world != client.level) {
            world = client.level;
            bursts.clear();
            trail.clear();
        }
        long now = System.currentTimeMillis();
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        Vec3 me = player.getPosition(partial);
        // всё собирается в список четырёхугольников и отправляется одним вызовом
        var mesh = new Mesh(camera);
        Sky.draw(mesh);
        Extra.shapes(mesh, partial);
        Cosmetics.draw(mesh, partial);

        float life = S.f("3d.time") * 1000;
        bursts.removeIf(b -> now - b.start() > life);
        for (var b : bursts) {
            float t = (now - b.start()) / life;
            float fade = (1 - t) * (1 - t);
            float out = 1 - (1 - t) * (1 - t) * (1 - t);
            switch (b.type()) {
                case JUMP -> {
                    double r = 0.3 + out * S.f("3d.jumpRadius");
                    mesh.disc(b.pos(), r * 0.55, r, 0, fade);
                    mesh.disc(b.pos(), r, r + 0.08, fade, 0);
                }
                case HIT -> {
                    double r = 0.15 + out * 1.1;
                    mesh.band(b.pos(), r, -0.05, 0.05, fade, fade);
                }
                default -> {
                    // столб света: яркое ядро, широкое сияние и ударная волна по земле
                    double h = b.height() * Math.min(1, t * 4);
                    double wide = S.f("3d.beamWidth") * (1 - t * 0.6);
                    mesh.band(b.pos(), wide * 0.35, 0, h, fade, 0);
                    mesh.band(b.pos(), wide, 0, h * 0.75, fade * 0.5f, 0);
                    double r = 0.2 + out * 3.5;
                    mesh.disc(b.pos().add(0, 0.05, 0), r * 0.4, r, 0, fade);
                    for (int i = 0; i < 3; i++) {
                        mesh.band(b.pos(), 0.5 + i * 0.15, t * 2.5 + i * 0.35, t * 2.5 + i * 0.35 + 0.06, fade, fade);
                    }
                }
            }
        }

        var target = Config.enabled[Config.ESP] ? Hud.currentTarget(client) : null;
        if (target != null && S.on("3d.target")) {
            Vec3 pos = target.getPosition(partial);
            double r = target.getBbWidth() * 0.8 + 0.2;
            double phase = now * 0.003 * S.f("3d.targetSpeed");
            double y = (Math.sin(phase) + 1) / 2 * target.getBbHeight();
            // хвост тянется за кольцом против движения
            double tail = -Math.cos(phase) * 0.4;
            mesh.band(pos, r, y, y + tail, 0.9f, 0);
            mesh.band(pos, r, y - 0.015, y + 0.015, 1, 1);
        }

        if (Config.enabled[Config.HAT] && S.i("3d.hatMode") > 0
                && !client.options.getCameraType().isFirstPerson() && !player.isInvisible()) {
            double r = S.f("hat.radius");
            Vec3 base = me.add(0, player.getBbHeight() + S.f("hat.y"), 0);
            mesh.cone(base, r, 0.32);
            mesh.band(base, r, -0.012, 0.012, 1, 1);
        }

        if (Config.enabled[Config.TRAIL] && S.i("3d.trailMode") > 0) {
            if (trail.isEmpty() || trail.getLast().pos().distanceToSqr(me) > 0.01) {
                // после телепорта не тянем ленту через весь мир
                if (!trail.isEmpty() && trail.getLast().pos().distanceToSqr(me) > 16) trail.clear();
                trail.add(new Point(me, now));
            }
            float length = S.f("3d.trailTime") * 1000;
            trail.removeIf(p -> now - p.time() > length);
            double high = S.f("3d.trailHeight");
            for (int i = 1; i < trail.size(); i++) {
                Point a = trail.get(i - 1), b = trail.get(i);
                float fa = 1 - (now - a.time()) / length, fb = 1 - (now - b.time()) / length;
                mesh.quad(a.pos().add(0, 0.1, 0), fa * 0.7f, b.pos().add(0, 0.1, 0), fb * 0.7f,
                        b.pos().add(0, 0.1 + high, 0), 0, a.pos().add(0, 0.1 + high, 0), 0, i * 0.02f);
            }
        } else {
            trail.clear();
        }

        if (mesh.vertices.isEmpty()) return;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugFilledBox(), mesh::write);
    }

    private record Vertex(float x, float y, float z, int color) {}

    static final class Mesh {
        final List<Vertex> vertices = new ArrayList<>();
        private final Vec3 camera;
        private final int alpha = S.i("3d.alpha");

        /** Вершина с готовым цветом, координаты относительно камеры. */
        void raw(float x, float y, float z, int color) {
            vertices.add(new Vertex(x, y, z, color));
        }

        Mesh(Vec3 camera) {
            this.camera = camera;
        }

        private Vertex vertex(Vec3 p, float a, float offset) {
            int color = (int) (Math.clamp(a, 0f, 1f) * alpha) << 24 | S.rgb("3d", offset);
            return new Vertex((float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z), color);
        }

        /** Четырёхугольник с двух сторон, чтобы был виден под любым углом. */
        void quad(Vec3 a, float aa, Vec3 b, float ab, Vec3 c, float ac, Vec3 d, float ad, float offset) {
            Vertex va = vertex(a, aa, offset), vb = vertex(b, ab, offset);
            Vertex vc = vertex(c, ac, offset), vd = vertex(d, ad, offset);
            vertices.add(va);
            vertices.add(vb);
            vertices.add(vc);
            vertices.add(vd);
            vertices.add(vd);
            vertices.add(vc);
            vertices.add(vb);
            vertices.add(va);
        }

        /** Двусторонний четырёхугольник своим цветом (ARGB), а не общим цветом 3D. */
        void tint(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb) {
            Vec3[] p = {a, b, c, d, d, c, b, a};
            for (var v : p) {
                raw((float) (v.x - camera.x), (float) (v.y - camera.y), (float) (v.z - camera.z), argb);
            }
        }

        private static Vec3 around(Vec3 c, double r, int i, double y) {
            double angle = Math.PI * 2 * i / SEGMENTS;
            return c.add(Math.cos(angle) * r, y, Math.sin(angle) * r);
        }

        private static float phase(int i) {
            // туда и обратно, чтобы на стыке круга не было шва
            return Math.abs(i * 2f / SEGMENTS - 1) * 0.5f;
        }

        /** Плоское кольцо на земле. */
        void disc(Vec3 c, double inner, double outer, float innerAlpha, float outerAlpha) {
            for (int i = 0; i < SEGMENTS; i++) {
                quad(around(c, inner, i, 0), innerAlpha, around(c, inner, i + 1, 0), innerAlpha,
                        around(c, outer, i + 1, 0), outerAlpha, around(c, outer, i, 0), outerAlpha, phase(i));
            }
        }

        /** Стенка цилиндра между двумя высотами. */
        void band(Vec3 c, double r, double from, double to, float fromAlpha, float toAlpha) {
            for (int i = 0; i < SEGMENTS; i++) {
                quad(around(c, r, i, from), fromAlpha, around(c, r, i + 1, from), fromAlpha,
                        around(c, r, i + 1, to), toAlpha, around(c, r, i, to), toAlpha, phase(i));
            }
        }

        void cone(Vec3 base, double r, double height) {
            Vec3 top = base.add(0, height, 0);
            for (int i = 0; i < SEGMENTS; i++) {
                quad(around(base, r, i, 0), 0.55f, around(base, r, i + 1, 0), 0.55f, top, 0.8f, top, 0.8f, phase(i));
            }
        }

        void write(PoseStack.Pose pose, VertexConsumer out) {
            for (var v : vertices) out.addVertex(pose, v.x(), v.y(), v.z()).setColor(v.color());
        }
    }
}
