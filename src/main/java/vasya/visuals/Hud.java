package vasya.visuals;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class Hud {
    static long lastHit;
    static boolean editing;

    /** Где каждый элемент нарисован в последнем кадре: x, y, ширина, высота. */
    static final int[][] bounds = new int[Config.NAMES.length][4];
    private static final List<Long> clicks = new ArrayList<>();
    private static boolean attackWasDown;

    private static LivingEntity shown;
    private static long seen;
    private static float targetAlpha;
    private static float healthBar = 1;
    private static final float[] keyGlow = new float[5];
    private static long lastFrame = System.currentTimeMillis();

    /** Цель, на которую смотрели последние две секунды, или null. */
    static LivingEntity currentTarget(Minecraft client) {
        if (client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living && !living.isInvisible()
                && S.allowed("esp", living)) {
            return living;
        }
        boolean recent = shown != null && System.currentTimeMillis() - seen < 2000;
        return recent && S.allowed("esp", shown) && shown.isAlive() && !shown.isInvisible() && shown.level() == client.level ? shown : null;
    }

    /** Переводит сохранённую позицию в пиксели и запоминает рамку элемента. */
    private static int[] at(GuiGraphicsExtractor g, int id, int w, int h) {
        int[] box = bounds[id];
        float scale = S.f("scale." + id);
        int sw = (int) (w * scale), sh = (int) (h * scale);
        box[0] = (int) (Config.posX[id] * Math.max(0, g.guiWidth() - sw));
        box[1] = (int) (Config.posY[id] * Math.max(0, g.guiHeight() - sh));
        box[2] = sw;
        box[3] = sh;
        // дальше элемент рисуется от своего угла; после рисования нужен popMatrix
        g.pose().pushMatrix();
        g.pose().translate(box[0], box[1]);
        g.pose().scale(scale, scale);
        return new int[]{0, 0, w, h};
    }

    static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
        Extra.hud(g);
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null) return;
        long now = System.currentTimeMillis();
        float dt = Math.min((now - lastFrame) / 1000f, 0.1f);
        lastFrame = now;
        for (int[] box : bounds) box[2] = 0;
        if (client.gui.screen() instanceof MenuScreen menu && menu.hidesHud()) return;

        Marks.hud(g, delta.getGameTimeDeltaPartialTick(false));
        if (Config.enabled[Config.LOWHP] && player.getHealth() <= S.f("low.hp")) lowHealth(g, now);
        if (Config.enabled[Config.ARMOR]) armor(g, client);

        if (Config.enabled[Config.WATERMARK]) {
            var info = client.getConnection() == null ? null : client.getConnection().getPlayerInfo(player.getUUID());
            String text = client.getFps() + " fps   " + (info == null ? 0 : info.getLatency()) + " ms";
            int w = client.font.width(text) + 14;
            int[] b = at(g, Config.WATERMARK, w, 18);
            Draw.panel(g, b[0], b[1], w, 18);
            g.text(client.font, text, b[0] + 7, b[1] + 5, 0xFFFFFFFF, true);
            g.pose().popMatrix();
        }

        if (Config.enabled[Config.INFO]) {
            String xyz = String.format(Locale.ROOT, "XYZ  %.0f  %.0f  %.0f", player.getX(), player.getY(), player.getZ());
            var motion = player.getDeltaMovement();
            String speed = String.format(Locale.ROOT, "%.1f блок/с", Math.hypot(motion.x, motion.z) * 20);
            int w = Math.max(client.font.width(xyz), client.font.width(speed)) + 14;
            int[] b = at(g, Config.INFO, w, 30);
            int y = b[1];
            Draw.panel(g, b[0], y, w, 30);
            g.text(client.font, xyz, b[0] + 7, y + 7, 0xFFFFFFFF, true);
            g.text(client.font, speed, b[0] + 7, y + 18, 0xFF000000 | Config.color(0.2f), true);
            g.pose().popMatrix();
        }

        if (Config.enabled[Config.LIST]) list(g, client);
        if (Config.enabled[Config.KEYS]) keys(g, client, dt);
        if (Config.enabled[Config.TARGET]) target(g, client, now, dt);
        if (Config.enabled[Config.HITMARKER]) Extra.hitmarker(g);
        if (Config.enabled[Config.EFFECTS]) effects(g, client);
        if (Config.enabled[Config.COMPASS]) compass(g, client);
        if (Config.enabled[Config.CPS]) cps(g, client, now);
        if (Config.enabled[Config.COOLDOWN]) cooldown(g, client);
        if (Config.enabled[Config.KILL]) flash(g, now);
        if (Config.enabled[Config.KILL] && S.on("kill.text")) killBanner(g, client, now);
    }

    private static void list(GuiGraphicsExtractor g, Minecraft client) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < Config.NAMES.length; i++) {
            if (i != Config.LIST && Config.enabled[i]) names.add(Config.NAMES[i]);
        }
        names.sort(Comparator.comparingInt((String s) -> client.font.width(s)).reversed());
        if (names.isEmpty()) return;
        int widest = client.font.width(names.get(0)) + 11;
        int[] b = at(g, Config.LIST, widest, names.size() * 12);
        int y = b[1];
        for (String name : names) {
            int w = client.font.width(name) + 10;
            int x = b[0] + widest - 1 - w;
            int color = 0xFFE8E8EE;
            g.fill(x + w, y + 2, x + w + 1, y + 10, 0xFF000000 | Config.color(0));
            g.text(client.font, name, x + 5, y + 2, color, true);
            y += 12;
        }
        g.pose().popMatrix();
    }

    private static void keys(GuiGraphicsExtractor g, Minecraft client, float dt) {
        var o = client.options;
        KeyMapping[] keys = {o.keyUp, o.keyLeft, o.keyDown, o.keyRight, o.keyJump};
        String[] labels = {"W", "A", "S", "D", "———"};
        int[] b = at(g, Config.KEYS, 64, 64);
        int x = b[0], y = b[1];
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
        g.pose().popMatrix();
    }

    private static void target(GuiGraphicsExtractor g, Minecraft client, long now, float dt) {
        if (client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living && !living.isInvisible()
                && S.allowed("panel", living)) {
            if (living != shown) healthBar = fraction(living);
            shown = living;
            seen = now;
        }
        if (editing) {
            int[] b = at(g, Config.TARGET, 120, 32);
            Draw.panel(g, b[0], b[1], 120, 32);
            g.text(client.font, "Панель цели", b[0] + 8, b[1] + 8, 0xFFFFFFFF, true);
            Draw.gradient(g, b[0] + 8, b[1] + 23, 80, 2);
            g.pose().popMatrix();
            return;
        }
        boolean visible = shown != null && S.allowed("panel", shown) && now - seen < 1200 && shown.isAlive() && !shown.isInvisible();
        targetAlpha += ((visible ? 1 : 0) - targetAlpha) * Math.min(1, dt * 10);
        if (shown == null || targetAlpha < 0.05f) return;

        healthBar += (fraction(shown) - healthBar) * Math.min(1, dt * 8);
        String name = shown.getName().getString();
        // ширина с запасом под имя и здоровье в одной строке
        String health = String.format(Locale.ROOT, "%.1f HP", shown.getHealth());
        int w = Math.max(120, client.font.width(name) + 70);
        // панель плавно выезжает на своё место
        int[] b = at(g, Config.TARGET, w, 32);
        int x = b[0] + (int) ((1 - targetAlpha) * 30);
        int y = b[1];
        Draw.panel(g, x, y, w, 32);
        g.text(client.font, name, x + 8, y + 8, 0xFFFFFFFF, true);
        g.text(client.font, health, x + w - 8 - client.font.width(health), y + 8, 0xFFB8B8C8, true);
        g.fill(x + 8, y + 23, x + w - 8, y + 25, 0x40FFFFFF);
        int bar = (int) ((w - 16) * healthBar);
        if (bar > 0) Draw.gradient(g, x + 8, y + 23, bar, 2);
        g.pose().popMatrix();
    }

    private static float fraction(LivingEntity entity) {
        return Math.clamp(entity.getHealth() / entity.getMaxHealth(), 0f, 1f);
    }

    private static void effects(GuiGraphicsExtractor g, Minecraft client) {
        List<String> lines = new ArrayList<>();
        for (var effect : client.player.getActiveEffects()) {
            int seconds = effect.getDuration() / 20;
            String time = effect.isInfiniteDuration() ? "∞" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            String level = effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "";
            lines.add(effect.getEffect().value().getDisplayName().getString() + level + "  " + time);
        }
        if (lines.isEmpty() && editing) lines.add("Эффекты зелий");
        if (lines.isEmpty()) return;
        int w = 14;
        for (String line : lines) w = Math.max(w, client.font.width(line) + 14);
        int[] b = at(g, Config.EFFECTS, w, lines.size() * 11 + 8);
        Draw.panel(g, b[0], b[1], w, b[3]);
        int y = b[1] + 5;
        for (String line : lines) {
            g.text(client.font, line, b[0] + 7, y, 0xFFFFFFFF, true);
            y += 11;
        }
        g.pose().popMatrix();
    }

    private static void compass(GuiGraphicsExtractor g, Minecraft client) {
        int[] b = at(g, Config.COMPASS, 160, 18);
        Draw.panel(g, b[0], b[1], 160, 18);
        float yaw = client.player.getYRot();
        String[] sides = {"Ю", "ЮЗ", "З", "СЗ", "С", "СВ", "В", "ЮВ"};
        for (int i = 0; i < sides.length; i++) {
            // разница между стороной света и взглядом в пределах -180..180
            float diff = ((i * 45 - yaw) % 360 + 540) % 360 - 180;
            if (Math.abs(diff) > 70) continue;
            g.centeredText(client.font, sides[i], b[0] + 80 + (int) diff, b[1] + 5, 0xFFFFFFFF);
        }
        Marks.compass(g, b[0] + 80, b[1] + 1);
        g.fill(b[0] + 80, b[1] + 15, b[0] + 81, b[1] + 18, 0xFF000000 | Config.color(0));
        g.pose().popMatrix();
    }

    private static void cps(GuiGraphicsExtractor g, Minecraft client, long now) {
        // считается по кадрам, поэтому очень быстрые клики при низком FPS могут теряться
        boolean down = client.options.keyAttack.isDown();
        if (down && !attackWasDown) clicks.add(now);
        attackWasDown = down;
        clicks.removeIf(time -> now - time > 1000);
        String text = clicks.size() + " CPS";
        int w = client.font.width(text) + 14;
        int[] b = at(g, Config.CPS, w, 18);
        Draw.panel(g, b[0], b[1], w, 18);
        g.text(client.font, text, b[0] + 7, b[1] + 5, 0xFFFFFFFF, true);
        g.pose().popMatrix();
    }

    private static void cooldown(GuiGraphicsExtractor g, Minecraft client) {
        float charge = Math.clamp(client.player.getAttackStrengthScale(0), 0f, 1f);
        boolean preview = editing || client.gui.screen() instanceof MenuScreen;
        if (preview) charge = (System.currentTimeMillis() % 1200) / 1200f;
        else if (charge >= 1 && S.on("cd.hide")) return;
        int w = S.i("cd.width"), h = S.i("cd.height");
        int total = h + (S.on("cd.percent") ? 10 : 0);
        int[] b = at(g, Config.COOLDOWN, w, total);
        g.fill(b[0], b[1], b[0] + w, b[1] + h, 0x80000000);
        g.fill(b[0], b[1], b[0] + Math.round(w * charge), b[1] + h, 0xFF000000 | S.rgb("cd", 0));
        if (S.on("cd.percent")) {
            g.centeredText(client.font, Math.round(charge * 100) + "%", b[0] + w / 2, b[1] + h + 2, 0xFFFFFFFF);
        }
        g.pose().popMatrix();
    }

    /** Цветное свечение по краям экрана после убийства. */
    private static void flash(GuiGraphicsExtractor g, long now) {
        long age = now - Effects.killTime;
        if (age > 600) return;
        int alpha = (int) (S.i("3d.flash") * (1 - age / 600f));
        if (alpha < 5) return;
        int edge = alpha << 24 | S.rgb("3d", 0), clear = edge & 0xFFFFFF;
        int w = g.guiWidth(), h = g.guiHeight(), size = h / 4;
        g.fillGradient(0, 0, w, size, edge, clear);
        g.fillGradient(0, h - size, w, h, clear, edge);
    }

    private static void lowHealth(GuiGraphicsExtractor g, long now) {
        int alpha = (int) (S.i("low.alpha") * (0.7 + 0.3 * Math.sin(now / 180.0)));
        int edge = alpha << 24 | 0xC0101C, clear = 0xC0101C;
        int w = g.guiWidth(), h = g.guiHeight(), size = h / 4;
        g.fillGradient(0, 0, w, size, edge, clear);
        g.fillGradient(0, h - size, w, h, clear, edge);
    }

    private static void armor(GuiGraphicsExtractor g, Minecraft client) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        boolean any = editing;
        for (var slot : slots) any |= !client.player.getItemBySlot(slot).isEmpty();
        if (!any) return;
        int[] b = at(g, Config.ARMOR, 80, 22);
        Draw.panel(g, b[0], b[1], 80, 22);
        for (int i = 0; i < slots.length; i++) {
            var stack = client.player.getItemBySlot(slots[i]);
            if (stack.isEmpty()) continue;
            g.item(stack, b[0] + 3 + i * 19, b[1] + 3);
            g.itemDecorations(client.font, stack, b[0] + 3 + i * 19, b[1] + 3);
        }
        g.pose().popMatrix();
    }

    private static void killBanner(GuiGraphicsExtractor g, Minecraft client, long now) {
        long age = now - Effects.killTime;
        if (age > 1800) return;
        float pop = 1 + Math.max(0, 1 - age / 200f) * 0.8f;
        int alpha = (int) (255 * Math.min(1, (1800 - age) / 400f));
        if (alpha < 8) return;
        String text = Effects.streak > 1 ? "СЕРИЯ x" + Effects.streak : "УБИЙСТВО";
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() * 0.3f);
        g.pose().scale(2 * pop, 2 * pop);
        g.centeredText(client.font, text, 0, -4, alpha << 24 | Config.color(0));
        g.centeredText(client.font, Effects.victim, 0, 7, alpha << 24 | 0xFFFFFF);
        g.pose().popMatrix();
    }
}
