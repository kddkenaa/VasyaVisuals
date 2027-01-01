package vasya.visuals;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class Hud {
    static long lastHit;

    private static LivingEntity shown;
    private static long seen;
    private static float targetAlpha;
    private static float healthBar = 1;
    private static final float[] keyGlow = new float[5];
    private static long lastFrame = System.currentTimeMillis();

    /** Цель, на которую смотрели последние две секунды, или null. */
    static LivingEntity currentTarget(Minecraft client) {
        if (client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living && !living.isInvisible()) {
            return living;
        }
        boolean recent = shown != null && System.currentTimeMillis() - seen < 2000;
        return recent && shown.isAlive() && !shown.isInvisible() && shown.level() == client.level ? shown : null;
    }

    static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null) return;
        long now = System.currentTimeMillis();
        float dt = Math.min((now - lastFrame) / 1000f, 0.1f);
        lastFrame = now;

        if (Config.enabled[Config.WATERMARK]) {
            var info = client.getConnection() == null ? null : client.getConnection().getPlayerInfo(player.getUUID());
            String text = client.getFps() + " fps   " + (info == null ? 0 : info.getLatency()) + " ms";
            int w = client.font.width(text) + 14;
            Draw.panel(g, 6, 6, w, 18);
            g.text(client.font, text, 13, 12, 0xFFFFFFFF, true);
        }

        if (Config.enabled[Config.INFO]) {
            String xyz = String.format(Locale.ROOT, "XYZ  %.0f  %.0f  %.0f", player.getX(), player.getY(), player.getZ());
            var motion = player.getDeltaMovement();
            String speed = String.format(Locale.ROOT, "%.1f блок/с", Math.hypot(motion.x, motion.z) * 20);
            int w = Math.max(client.font.width(xyz), client.font.width(speed)) + 14;
            int y = g.guiHeight() - 38;
            Draw.panel(g, 6, y, w, 30);
            g.text(client.font, xyz, 13, y + 7, 0xFFFFFFFF, true);
            g.text(client.font, speed, 13, y + 18, 0xFF000000 | Config.color(0.2f), true);
        }

        if (Config.enabled[Config.LIST]) list(g, client);
        if (Config.enabled[Config.KEYS]) keys(g, client, dt);
        if (Config.enabled[Config.TARGET]) target(g, client, now, dt);
        if (Config.enabled[Config.HITMARKER]) hitmarker(g, now);
    }

    private static void list(GuiGraphicsExtractor g, Minecraft client) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < Config.NAMES.length; i++) {
            if (i != Config.LIST && Config.enabled[i]) names.add(Config.NAMES[i]);
        }
        names.sort(Comparator.comparingInt((String s) -> client.font.width(s)).reversed());
        int y = 6;
        for (String name : names) {
            int w = client.font.width(name) + 10;
            int x = g.guiWidth() - w - 6;
            int color = 0xFFE8E8EE;
            g.fill(x + w, y + 2, x + w + 1, y + 10, 0xFF000000 | Config.color(0));
            g.text(client.font, name, x + 5, y + 2, color, true);
            y += 12;
        }
    }

    private static void keys(GuiGraphicsExtractor g, Minecraft client, float dt) {
        var o = client.options;
        KeyMapping[] keys = {o.keyUp, o.keyLeft, o.keyDown, o.keyRight, o.keyJump};
        String[] labels = {"W", "A", "S", "D", "———"};
        int x = g.guiWidth() - 72, y = g.guiHeight() - 72;
        int[][] box = {{22, 0, 20}, {0, 22, 20}, {22, 22, 20}, {44, 22, 20}, {0, 44, 64}};
        for (int i = 0; i < keys.length; i++) {
            float goal = keys[i].isDown() ? 1 : 0;
            keyGlow[i] += (goal - keyGlow[i]) * Math.min(1, dt * 18);
            int bx = x + box[i][0], by = y + box[i][1], w = box[i][2];
            Draw.round(g, bx, by, w, 20, 0x60000000);
            int alpha = (int) (keyGlow[i] * 110);
            if (alpha > 4) Draw.round(g, bx, by, w, 20, alpha << 24 | 0xFFFFFF);
            g.centeredText(client.font, labels[i], bx + w / 2, by + 6, 0xFFFFFFFF);
        }
    }

    private static void target(GuiGraphicsExtractor g, Minecraft client, long now, float dt) {
        if (client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living && !living.isInvisible()) {
            if (living != shown) healthBar = fraction(living);
            shown = living;
            seen = now;
        }
        boolean visible = shown != null && now - seen < 1200 && shown.isAlive() && !shown.isInvisible();
        targetAlpha += ((visible ? 1 : 0) - targetAlpha) * Math.min(1, dt * 10);
        if (shown == null || targetAlpha < 0.05f) return;

        healthBar += (fraction(shown) - healthBar) * Math.min(1, dt * 8);
        String name = shown.getName().getString();
        // ширина с запасом под имя и здоровье в одной строке
        String health = String.format(Locale.ROOT, "%.1f HP", shown.getHealth());
        int w = Math.max(120, client.font.width(name) + 70);
        // панель выезжает справа от прицела
        int x = g.guiWidth() / 2 + 14 + (int) ((1 - targetAlpha) * 30);
        int y = g.guiHeight() / 2 + 12;
        Draw.panel(g, x, y, w, 32);
        g.text(client.font, name, x + 8, y + 8, 0xFFFFFFFF, true);
        g.text(client.font, health, x + w - 8 - client.font.width(health), y + 8, 0xFFB8B8C8, true);
        g.fill(x + 8, y + 23, x + w - 8, y + 25, 0x40FFFFFF);
        int bar = (int) ((w - 16) * healthBar);
        if (bar > 0) Draw.gradient(g, x + 8, y + 23, bar, 2);
    }

    private static float fraction(LivingEntity entity) {
        return Math.clamp(entity.getHealth() / entity.getMaxHealth(), 0f, 1f);
    }

    private static void hitmarker(GuiGraphicsExtractor g, long now) {
        long age = now - lastHit;
        if (age > 250) return;
        float left = 1 - age / 250f;
        int color = (int) (left * 255) << 24 | Config.color(0);
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        int gap = 4 + (int) ((1 - left) * 5);
        for (int i = 0; i < 4; i++) {
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    int x = cx + sx * (gap + i), y = cy + sy * (gap + i);
                    g.fill(x, y, x + 1, y + 1, color);
                }
            }
        }
    }
}
