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
    private static final float[] keyGlow = new float[7];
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
    static int[] at(GuiGraphicsExtractor g, int id, int w, int h) {
        int[] box = bounds[id];
        float scale = S.f("scale." + id);
        Draw.style = S.ALL.containsKey("bg." + id) ? S.i("bg." + id) : 0;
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
            List<String> parts = new ArrayList<>();
            if (S.on("wm.name")) parts.add("VasyaVisuals");
            if (S.on("wm.fps")) parts.add(client.getFps() + " fps");
            if (S.on("wm.ping")) parts.add((info == null ? 0 : info.getLatency()) + " ms");
            if (S.on("wm.clock")) parts.add(java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
            String text = parts.isEmpty() ? "VasyaVisuals" : String.join("   ", parts);
            int w = client.font.width(text) + 14;
            int[] b = at(g, Config.WATERMARK, w, 18);
            Draw.panel(g, b[0], b[1], w, 18);
            g.text(client.font, text, b[0] + 7, b[1] + 5, 0xFFFFFFFF, true);
            g.pose().popMatrix();
        }

        if (Config.enabled[Config.INFO]) Panels.info(g, client);

        if (Config.enabled[Config.LIST]) list(g, client);
        if (Config.enabled[Config.KEYS]) keys(g, client, dt);
        if (Config.enabled[Config.TARGET]) target(g, client, now, dt);
        if (Config.enabled[Config.HITMARKER]) Extra.hitmarker(g);
        if (Config.enabled[Config.EFFECTS]) Panels.effects(g, client);
        if (Config.enabled[Config.COMPASS]) compass(g, client);
        if (Config.enabled[Config.CPS]) cps(g, client, now);
        if (Config.enabled[Config.COOLDOWN]) cooldown(g, client);
        if (Config.enabled[Config.COOLITEMS]) Cooldowns.draw(g, client, delta.getGameTimeDeltaPartialTick(false));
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
            int style = S.i("list.style");
            int color = style == 2 ? 0xFF000000 | Config.color(y / 300f) : 0xFFE8E8EE;
            if (style == 0) g.fill(x + w, y + 2, x + w + 1, y + 10, 0xFF000000 | Config.color(0));
            if (style == 1) g.fill(x, y, x + w, y + 12, S.i("ui.alpha") << 24);
            g.text(client.font, name, x + 5, y + 2, color, true);
            y += 12;
        }
        g.pose().popMatrix();
    }

    private static void keys(GuiGraphicsExtractor g, Minecraft client, float dt) {
        var o = client.options;
        KeyMapping[] keys = {o.keyUp, o.keyLeft, o.keyDown, o.keyRight, o.keyJump, o.keyAttack, o.keyUse};
        String[] labels = {"W", "A", "S", "D", "———", "ЛКМ", "ПКМ"};
        boolean space = S.on("keys.space"), mouse = S.on("keys.mouse");
        int mouseY = space ? 66 : 44;
        int[][] box = {{22, 0, 20}, {0, 22, 20}, {22, 22, 20}, {44, 22, 20}, {0, 44, 64}, {0, mouseY, 31}, {33, mouseY, 31}};
        int[] b = at(g, Config.KEYS, 64, mouse ? mouseY + 20 : space ? 64 : 42);
        for (int i = 0; i < keys.length; i++) {
            if (i == 4 && !space || i > 4 && !mouse) continue;
            if (i >= keyGlow.length) break;
            float goal = keys[i].isDown() ? 1 : 0;
            keyGlow[i] += (goal - keyGlow[i]) * Math.min(1, dt * 18);
            int bx = b[0] + box[i][0], by = b[1] + box[i][1], w = box[i][2];
            Draw.round(g, bx, by, w, 20, S.i("keys.alpha") << 24);
            int alpha = (int) (keyGlow[i] * 140);
            int tint = S.on("keys.theme") ? Config.color(i * 0.1f) : 0xFFFFFF;
            if (alpha > 4) Draw.round(g, bx, by, w, 20, alpha << 24 | tint);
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
            Panels.target(g, client, null, "Панель цели", 0.7f, 0);
            return;
        }
        boolean visible = shown != null && S.allowed("panel", shown) && now - seen < 1200 && shown.isAlive() && !shown.isInvisible();
        targetAlpha += ((visible ? 1 : 0) - targetAlpha) * Math.min(1, dt * 10);
        if (shown == null || targetAlpha < 0.05f) return;

        healthBar += (fraction(shown) - healthBar) * Math.min(1, dt * 8);
        Panels.target(g, client, shown, shown.getName().getString(), Math.clamp(healthBar, 0f, 1f),
                (int) ((1 - targetAlpha) * 30));
    }

    private static float fraction(LivingEntity entity) {
        return Math.clamp(entity.getHealth() / entity.getMaxHealth(), 0f, 1f);
    }

    private static void compass(GuiGraphicsExtractor g, Minecraft client) {
        int width = S.i("compass.width"), half = width / 2;
        int[] b = at(g, Config.COMPASS, width, 18);
        Draw.panel(g, b[0], b[1], width, 18);
        float yaw = client.player.getYRot();
        String[] sides = {"Ю", "ЮЗ", "З", "СЗ", "С", "СВ", "В", "ЮВ"};
        for (int i = 0; i < sides.length; i++) {
            // разница между стороной света и взглядом в пределах -180..180
            float diff = ((i * 45 - yaw) % 360 + 540) % 360 - 180;
            if (Math.abs(diff) > half - 10) continue;
            g.centeredText(client.font, sides[i], b[0] + half + (int) diff, b[1] + 5, 0xFFFFFFFF);
        }
        Marks.compass(g, b[0] + half, b[1] + 1, half - 5);
        if (S.on("compass.deg")) {
            g.centeredText(client.font, Math.floorMod(Math.round(yaw) + 180, 360) + "°", b[0] + half, b[1] + 20, 0xFFFFFFFF);
        }
        g.fill(b[0] + half, b[1] + 15, b[0] + half + 1, b[1] + 18, 0xFF000000 | Config.color(0));
        g.pose().popMatrix();
    }

    private static void cps(GuiGraphicsExtractor g, Minecraft client, long now) {
        // считается по кадрам, поэтому очень быстрые клики при низком FPS могут теряться
        boolean down = client.options.keyAttack.isDown()
                || S.on("cps.right") && client.options.keyUse.isDown();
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
        int edge = alpha << 24 | S.rgb("neon", 0), clear = edge & 0xFFFFFF;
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
        boolean vertical = S.on("armor.vertical"), percent = S.on("armor.percent");
        int cellW = vertical ? (percent ? 50 : 22) : (percent ? 28 : 19);
        int cellH = vertical ? 19 : (percent ? 30 : 22);
        int w = vertical ? cellW : cellW * 4 + 4, h = vertical ? cellH * 4 + 4 : cellH;
        int[] b = at(g, Config.ARMOR, w, h);
        Draw.panel(g, b[0], b[1], w, h);
        for (int i = 0; i < slots.length; i++) {
            var stack = client.player.getItemBySlot(slots[i]);
            if (stack.isEmpty()) continue;
            int x = b[0] + 3 + (vertical ? 0 : i * cellW), y = b[1] + 3 + (vertical ? i * cellH : 0);
            g.item(stack, x, y);
            g.itemDecorations(client.font, stack, x, y);
            if (S.on("armor.warn") && stack.isDamageableItem()
                    && (stack.getMaxDamage() - stack.getDamageValue()) * 100 <= stack.getMaxDamage() * S.i("armor.limit")
                    && System.currentTimeMillis() % 700 < 500) {
                // маленькие знаки прямо над предметом
                g.pose().pushMatrix();
                g.pose().translate(x + 8, y - 6);
                g.pose().scale(0.75f, 0.75f);
                g.centeredText(client.font, "!!!", 0, 0, 0xFFFF4040);
                g.pose().popMatrix();
            }
            if (percent && stack.isDamageableItem()) {
                String text = (stack.getMaxDamage() - stack.getDamageValue()) * 100 / stack.getMaxDamage() + "%";
                g.text(client.font, text, x + (vertical ? 20 : -1), y + (vertical ? 5 : 18), 0xFFFFFFFF, true);
            }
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
