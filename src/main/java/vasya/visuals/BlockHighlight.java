package vasya.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Подсветка блока под прицелом, плавно перетекает между блоками. */
final class BlockHighlight {
    private static AABB current;
    private static long last;

    /** Возвращает true, если ванильную рамку надо оставить. */
    static boolean draw(LevelRenderContext context, BlockOutlineRenderState outline) {
        var level = Minecraft.getInstance().level;
        if (!Config.enabled[Config.BLOCK] || level == null) return true;
        var pos = outline.pos();
        var shape = level.getBlockState(pos).getShape(level, pos);
        if (shape.isEmpty()) return true;
        AABB goal = shape.bounds().move(pos);

        long now = System.currentTimeMillis();
        // после паузы не летим через весь экран от старого блока
        if (current == null || now - last > 200) current = goal;
        double k = 1 - Math.exp(-(now - last) / 1000.0 * S.f("blk.smooth"));
        last = now;
        current = new AABB(
                lerp(current.minX, goal.minX, k), lerp(current.minY, goal.minY, k), lerp(current.minZ, goal.minZ, k),
                lerp(current.maxX, goal.maxX, k), lerp(current.maxY, goal.maxY, k), lerp(current.maxZ, goal.maxZ, k));

        Vec3 camera = context.levelState().cameraRenderState.pos;
        AABB box = current.move(-camera.x, -camera.y, -camera.z).inflate(0.003);
        float pulse = 1 - S.f("blk.pulse") * (float) (Math.sin(now / 250.0) + 1) / 2;
        int fill = (int) (S.i("blk.fill") * pulse) << 24 | S.rgb("blk", 0);
        int edge = (int) (S.i("blk.edge") * pulse) << 24 | S.rgb("blk", 0.35f);
        double t = S.f("blk.thick");

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugFilledBox(), (pose, buffer) -> {
            if (fill >>> 24 > 0) cube(pose, buffer, box, fill);
            if (edge >>> 24 == 0) return;
            double[] xs = {box.minX, box.maxX}, ys = {box.minY, box.maxY}, zs = {box.minZ, box.maxZ};
            for (int a = 0; a < 2; a++) {
                for (int b = 0; b < 2; b++) {
                    cube(pose, buffer, new AABB(box.minX, ys[a] - t, zs[b] - t, box.maxX, ys[a] + t, zs[b] + t), edge);
                    cube(pose, buffer, new AABB(xs[a] - t, box.minY, zs[b] - t, xs[a] + t, box.maxY, zs[b] + t), edge);
                    cube(pose, buffer, new AABB(xs[a] - t, ys[b] - t, box.minZ, xs[a] + t, ys[b] + t, box.maxZ), edge);
                }
            }
        });
        return S.on("blk.vanilla");
    }

    private static double lerp(double a, double b, double k) {
        return a + (b - a) * k;
    }

    private static void cube(PoseStack.Pose pose, VertexConsumer out, AABB b, int color) {
        float x = (float) b.minX, y = (float) b.minY, z = (float) b.minZ;
        float X = (float) b.maxX, Y = (float) b.maxY, Z = (float) b.maxZ;
        float[][] v = {
                {x, y, z}, {X, y, z}, {X, Y, z}, {x, Y, z},
                {X, y, Z}, {x, y, Z}, {x, Y, Z}, {X, Y, Z},
                {x, y, Z}, {x, y, z}, {x, Y, z}, {x, Y, Z},
                {X, y, z}, {X, y, Z}, {X, Y, Z}, {X, Y, z},
                {x, Y, z}, {X, Y, z}, {X, Y, Z}, {x, Y, Z},
                {x, y, Z}, {X, y, Z}, {X, y, z}, {x, y, z}};
        for (float[] p : v) out.addVertex(pose, p[0], p[1], p[2]).setColor(color);
    }
}
