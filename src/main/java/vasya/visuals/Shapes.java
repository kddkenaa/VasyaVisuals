package vasya.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Собирает всю геометрию кадра и отправляет одним вызовом. */
final class Shapes {
    static void draw(LevelRenderContext context) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        var mesh = new Mesh(camera);
        Sky.draw(mesh);
        Neon.draw(mesh, camera, partial);
        Cosmetics.draw(mesh, partial);
        if (mesh.vertices.isEmpty()) return;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugFilledBox(), mesh::write);
    }

    private record Vertex(float x, float y, float z, int color) {}

    static final class Mesh {
        final List<Vertex> vertices = new ArrayList<>();
        private final Vec3 camera;

        /** Вершина с готовым цветом, координаты относительно камеры. */
        void raw(float x, float y, float z, int color) {
            vertices.add(new Vertex(x, y, z, color));
        }

        Mesh(Vec3 camera) {
            this.camera = camera;
        }

        /** Двусторонний четырёхугольник своим цветом (ARGB), а не общим цветом 3D. */
        void tint(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb) {
            Vec3[] p = {a, b, c, d, d, c, b, a};
            for (var v : p) {
                raw((float) (v.x - camera.x), (float) (v.y - camera.y), (float) (v.z - camera.z), argb);
            }
        }

        void write(PoseStack.Pose pose, VertexConsumer out) {
            for (var v : vertices) out.addVertex(pose, v.x(), v.y(), v.z()).setColor(v.color());
        }
    }
}
