package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

final class Crosshair {
    static boolean active() {
        var client = Minecraft.getInstance();
        return Config.enabled[Config.CROSSHAIR] && client.player != null
                && client.options.getCameraType().isFirstPerson();
    }

    static void draw(GuiGraphicsExtractor g) {
        var client = Minecraft.getInstance();
        var player = client.player;
        var motion = player.getDeltaMovement();
        int size = S.i("ch.size"), thick = S.i("ch.thick"), shape = S.i("ch.shape");
        int gap = S.i("ch.gap") + (int) Math.round(Math.min(1, Math.hypot(motion.x, motion.z) * 4) * S.i("ch.dyn"));
        boolean onTarget = S.on("ch.target") && client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living && !living.isInvisible();
        int color = S.i("ch.alpha") << 24 | (onTarget ? 0xFF3040 : S.rgb("ch", 0));

        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() / 2f);

        if (S.on("ch.charge")) {
            float charge = player.getAttackStrengthScale(0);
            if (charge < 1) ring(g, gap + size + 4, 1, color, charge);
        }

        g.pose().rotate((System.currentTimeMillis() % 100000) / 1000f * S.f("ch.spin"));
        int half = thick / 2;
        switch (shape) {
            case 0, 3 -> {
                rect(g, -half, -gap - size, thick, size, color);
                rect(g, -half, gap + 1, thick, size, color);
                rect(g, -gap - size, -half, size, thick, color);
                rect(g, gap + 1, -half, size, thick, color);
            }
            case 2 -> ring(g, size + gap, thick, color, 1);
            case 4 -> {
                int r = size + gap;
                rect(g, -r, -r, r * 2 + thick, thick, color);
                rect(g, -r, r, r * 2 + thick, thick, color);
                rect(g, -r, -r + thick, thick, r * 2 - thick, color);
                rect(g, r, -r + thick, thick, r * 2 - thick, color);
            }
            case 5 -> {
                int r = size + gap, len = Math.max(2, size / 2 + 1);
                for (int sx = -1; sx <= 1; sx += 2) {
                    for (int sy = -1; sy <= 1; sy += 2) {
                        rect(g, sx < 0 ? -r : r - len + 1, sy * r, len, 1, color);
                        rect(g, sx * r, sy < 0 ? -r : r - len + 1, 1, len, color);
                    }
                }
            }
            default -> { }
        }
        if (shape == 1) rect(g, -half - 1, -half - 1, thick + 1, thick + 1, color);
        if (shape == 3) rect(g, -half, -half, thick, thick, color);
        g.pose().popMatrix();
    }

    private static void rect(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        if (S.on("ch.outline")) g.fill(x - 1, y - 1, x + w + 1, y + h + 1, color & 0xFF000000);
        g.fill(x, y, x + w, y + h, color);
    }

    private static void ring(GuiGraphicsExtractor g, int radius, int thick, int color, float part) {
        int points = radius * 8;
        for (int i = 0; i < points * part; i++) {
            double angle = Math.PI * 2 * i / points - Math.PI / 2;
            int x = (int) Math.round(Math.cos(angle) * radius), y = (int) Math.round(Math.sin(angle) * radius);
            g.fill(x, y, x + thick, y + thick, color);
        }
    }
}
