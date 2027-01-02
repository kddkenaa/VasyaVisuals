package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Координаты, эффекты зелий и панель цели в нескольких вариантах. */
final class Panels {
    private static final String[] INFO = {"строка", "столбик", "цветные оси", "крупные", "с направлением"};
    private static final String[] TARGET = {"обычная", "компактная", "карточка", "неон", "процент", "сегменты", "с головой", "кольцо", "капсула", "срезы"};

    static void setup() {
        for (var m : S.MODULES) {
            if (m.feature == Config.TARGET) {
                S.module = m;
                S.group("Стиль", true);
                S.pick("panel.style", "Вариант", 0, TARGET);
                S.flag("panel.dist", "Расстояние", false);
                S.flag("panel.armor", "Очки брони", false);
            }
            if (m.category != 4) continue;
            S.module = m;
            S.group("Настройки", true);
            S.pick("bg." + m.feature, "Фон", 0, "тонкий", "плотный", "без фона", "рамка");
            switch (m.feature) {
                case Config.WATERMARK -> {
                    S.flag("wm.name", "Название мода", false);
                    S.flag("wm.fps", "FPS", true);
                    S.flag("wm.ping", "Пинг", true);
                    S.flag("wm.clock", "Часы", false);
                }
                case Config.INFO -> {
                    S.pick("info.style", "Вариант", 0, INFO);
                    S.flag("info.speed", "Блоков в секунду", true);
                    S.flag("info.nether", "Пересчёт в ад/обычный", false);
                }
                case Config.LIST -> S.pick("list.style", "Вариант", 0, "черта", "плашки", "цветной текст");
                case Config.KEYS -> {
                    S.flag("keys.space", "Пробел", true);
                    S.flag("keys.mouse", "Кнопки мыши", false);
                    S.flag("keys.theme", "Цвет темы при нажатии", false);
                    S.num("keys.alpha", "Фон клавиш", 96, 0, 220, 8);
                }
                case Config.EFFECTS -> {
                    S.pick("eff.view", "Вместо названия", 0, "иконка", "название", "иконка+название");
                    S.pick("eff.layout", "Расположение", 0, "список", "в ряд");
                    S.flag("eff.bar", "Мигать перед концом", true);
                }
                case Config.COMPASS -> {
                    S.num("compass.width", "Длина", 160, 80, 260, 10);
                    S.flag("compass.deg", "Градусы", false);
                }
                case Config.CPS -> S.flag("cps.right", "Считать правую кнопку", false);
                case Config.ARMOR -> {
                    S.flag("armor.vertical", "Столбиком", false);
                    S.flag("armor.percent", "Прочность в %", false);
                    S.flag("armor.warn", "!!! когда почти сломана", true);
                    S.num("armor.limit", "Порог прочности %", 15, 5, 50, 5);
                }
                default -> {}
            }
        }
    }

    // ---------- координаты ----------

    static void info(GuiGraphicsExtractor g, Minecraft client) {
        var player = client.player;
        int x = player.getBlockX(), y = player.getBlockY(), z = player.getBlockZ();
        int style = S.i("info.style");
        int white = 0xFFFFFFFF, accent = 0xFF000000 | Config.color(0.2f);
        List<String> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        switch (style) {
            case 1, 2 -> {
                int[] axis = {0xFFFF7A7A, 0xFF8CFF8C, 0xFF7AB8FF};
                String[] text = {"X  " + x, "Y  " + y, "Z  " + z};
                for (int i = 0; i < 3; i++) {
                    lines.add(text[i]);
                    colors.add(style == 2 ? axis[i] : white);
                }
            }
            case 4 -> {
                String[] sides = {"Юг +Z", "Запад -X", "Север -Z", "Восток +X"};
                int side = Math.floorMod(Math.round(player.getYRot() / 90), 4);
                lines.add(x + " / " + y + " / " + z);
                colors.add(white);
                lines.add(sides[side]);
                colors.add(accent);
            }
            default -> {
                lines.add("XYZ  " + x + "  " + y + "  " + z);
                colors.add(white);
            }
        }
        if (S.on("info.speed")) {
            // по реальному смещению за тик, а не по желаемой скорости
            double speed = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo) * 20;
            lines.add(String.format(Locale.ROOT, "%.1f блок/с", speed));
            colors.add(accent);
        }
        if (S.on("info.nether")) {
            boolean nether = client.level.dimension().identifier().getPath().equals("the_nether");
            lines.add((nether ? "Обычный: " : "Ад: ") + (nether ? x * 8 : Math.floorDiv(x, 8))
                    + "  " + (nether ? z * 8 : Math.floorDiv(z, 8)));
            colors.add(0xFFC9B3FF);
        }
        int scale = style == 3 ? 2 : 1;
        int w = 14;
        for (int i = 0; i < lines.size(); i++) {
            w = Math.max(w, client.font.width(lines.get(i)) * (i == 0 ? scale : 1) + 14);
        }
        int h = lines.size() * 11 + 8 + (scale - 1) * 10;
        int[] b = Hud.at(g, Config.INFO, w, h);
        Draw.panel(g, b[0], b[1], w, h);
        int line = b[1] + 5;
        for (int i = 0; i < lines.size(); i++) {
            int size = i == 0 ? scale : 1;
            g.pose().pushMatrix();
            g.pose().translate(b[0] + 7, line);
            g.pose().scale(size, size);
            g.text(client.font, lines.get(i), 0, 0, colors.get(i), true);
            g.pose().popMatrix();
            line += 11 + (size - 1) * 10;
        }
        g.pose().popMatrix();
    }

    // ---------- эффекты зелий ----------

    static void effects(GuiGraphicsExtractor g, Minecraft client) {
        List<MobEffectInstance> active = new ArrayList<>(client.player.getActiveEffects());
        if (active.isEmpty()) {
            if (!Hud.editing) return;
            int[] b = Hud.at(g, Config.EFFECTS, 90, 24);
            Draw.panel(g, b[0], b[1], 90, 24);
            g.text(client.font, "Эффекты", b[0] + 8, b[1] + 8, 0xFFFFFFFF, true);
            g.pose().popMatrix();
            return;
        }
        int view = S.i("eff.view");
        boolean row = S.i("eff.layout") == 1, icon = view != 1, name = view != 0;
        List<String> texts = new ArrayList<>();
        int widest = 0;
        for (var effect : active) {
            int seconds = effect.getDuration() / 20;
            String time = effect.isInfiniteDuration() ? "∞" : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
            String level = effect.getAmplifier() > 0 ? " " + roman(effect.getAmplifier() + 1) : "";
            String title = name ? effect.getEffect().value().getDisplayName().getString() : "";
            String text = (title + level).isBlank() ? time : (title + level).trim() + "  " + time;
            texts.add(text);
            widest = Math.max(widest, client.font.width(text));
        }
        int cell = widest + (icon ? 30 : 12);
        int w = row ? active.size() * (cell + 3) - 3 : cell;
        int h = row ? 24 : active.size() * 27 - 3;
        int[] b = Hud.at(g, Config.EFFECTS, w, h);
        for (int i = 0; i < active.size(); i++) {
            var effect = active.get(i);
            int x = b[0] + (row ? i * (cell + 3) : 0), y = b[1] + (row ? 0 : i * 27);
            Draw.panel(g, x, y, cell, 24);
            boolean ending = !effect.isInfiniteDuration() && effect.getDuration() < 200;
            // за 10 секунд до конца иконка и время мигают
            if (ending && S.on("eff.bar") && System.currentTimeMillis() % 600 < 250) continue;
            int tx = x + 6;
            var key = effect.getEffect().unwrapKey();
            if (icon && key.isPresent()) {
                Identifier id = key.get().identifier();
                g.blitSprite(RenderPipelines.GUI_TEXTURED,
                        Identifier.fromNamespaceAndPath(id.getNamespace(), "mob_effect/" + id.getPath()), x + 4, y + 3, 18, 18);
                tx = x + 25;
            }
            g.text(client.font, texts.get(i), tx, y + 8, ending ? 0xFFFF8A8A : 0xFFFFFFFF, true);
        }
        g.pose().popMatrix();
    }

    /** Уровень зелья римскими цифрами: 2 → II. */
    static String roman(int number) {
        int[] values = {100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] signs = {"C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        var text = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            for (; number >= values[i]; number -= values[i]) text.append(signs[i]);
        }
        return text.toString();
    }

    // ---------- панель цели ----------

    private static String details(Minecraft client, LivingEntity entity) {
        String extra = "";
        if (entity != null && S.on("panel.dist")) {
            extra += String.format(Locale.ROOT, "%.1f м  ", client.player.distanceTo(entity));
        }
        if (entity != null && S.on("panel.armor")) extra += "броня " + entity.getArmorValue();
        return extra;
    }

    private static void face(GuiGraphicsExtractor g, Minecraft client, LivingEntity entity, String name,
                             int x, int y, int size) {
        // в редакторе HUD цели нет, поэтому показываем свою голову
        LivingEntity shown = entity == null ? client.player : entity;
        if (shown instanceof AbstractClientPlayer player) {
            PlayerFaceExtractor.extractRenderState(g, player.getSkin(), x, y, size);
        } else {
            g.fill(x, y, x + size, y + size, 0xFF000000 | Config.color(0));
            g.centeredText(client.font, name.isEmpty() ? "?" : name.substring(0, 1), x + size / 2, y + size / 2 - 4, 0xFF101018);
        }
    }

    /** Кольцо (7), капсула (8) и срезы (9). */
    private static void neonCard(GuiGraphicsExtractor g, Minecraft client, LivingEntity entity, String name,
                                 float health, int slide, int style) {
        float points = entity == null ? 20f : entity.getHealth();
        String hp = String.format(Locale.ROOT, "%.1f HP", points);
        String extra = details(client, entity);
        int accent = Config.color(0), solid = 0xFF000000 | accent;
        int nameW = client.font.width(name), hpW = client.font.width(hp);
        int w = style == 7 ? Math.max(90, Math.max(nameW, client.font.width(extra)) + 14)
                : Math.max(170, nameW + hpW + (style == 8 ? 54 : 60));
        int h = style == 7 ? 76 : style == 8 ? 32 : 48;
        if (!extra.isEmpty()) h += 11;
        int[] b = Hud.at(g, Config.TARGET, w, h);
        int x = b[0] + slide, y = b[1];

        if (style == 7) {
            int cx = x + w / 2, cy = y + 28;
            Draw.ring(g, cx, cy, 28, 7, health, 0x30000000 | accent, 0x10FFFFFF);
            Draw.ring(g, cx, cy, 26, 3, health, solid, 0x40FFFFFF);
            Draw.ring(g, cx, cy, 22, 22, 1, 0xE6101018, 0);
            g.pose().pushMatrix();
            g.pose().translate(cx, cy - 7);
            g.pose().scale(1.6f, 1.6f);
            g.centeredText(client.font, String.valueOf((int) Math.ceil(points)), 0, 0, 0xFFFFFFFF);
            g.pose().popMatrix();
            g.centeredText(client.font, name, cx, y + 61, 0xFFFFFFFF);
            if (!extra.isEmpty()) g.centeredText(client.font, extra, cx, y + 73, 0xFFC9CCDA);
        } else if (style == 8) {
            Draw.capsule(g, x - 2, y - 2, w + 4, 36, w + 4, 0x30000000 | accent);
            Draw.capsule(g, x - 1, y - 1, w + 2, 34, w + 2, solid);
            Draw.capsule(g, x, y, w, 32, w, 0xF211111C);
            // здоровье заливает саму капсулу
            Draw.capsule(g, x, y, w, 32, Math.round(w * health), 0x66000000 | accent);
            face(g, client, entity, name, x + 10, y + 5, 22);
            g.text(client.font, name, x + 40, y + 12, 0xFFFFFFFF, true);
            g.text(client.font, hp, x + w - 14 - hpW, y + 12, 0xFFFFC4E6, true);
            if (!extra.isEmpty()) g.text(client.font, extra, x + 14, y + 35, 0xFFC9CCDA, true);
        } else {
            Draw.round(g, x, y, w, h, 0xD90D0D15);
            g.fill(x + 2, y - 2, x + w - 2, y + 3, 0x30000000 | accent);
            g.fill(x + 3, y - 1, x + w - 3, y + 2, 0x70000000 | accent);
            g.fill(x + 3, y, x + w - 3, y + 1, 0xFFFFFFFF);
            g.text(client.font, name, x + 8, y + 9, 0xFFFFFFFF, true);
            String percent = Math.round(health * 100) + "%";
            g.pose().pushMatrix();
            g.pose().translate(x + w - 8 - client.font.width(percent) * 1.6f, y + 6);
            g.pose().scale(1.6f, 1.6f);
            g.text(client.font, percent, 0, 0, 0xFFFFFFFF, true);
            g.pose().popMatrix();
            int step = (w - 20) / 10, filled = (int) Math.ceil(health * 10);
            for (int i = 0; i < 10; i++) {
                for (int row = 0; row < 8; row++) {
                    int left = x + 8 + i * step + (7 - row) / 2;
                    g.fill(left, y + 22 + row, left + step - 2, y + 23 + row, i < filled ? solid : 0x30FFFFFF);
                }
            }
            g.text(client.font, hp, x + 8, y + 35, 0xFFC9CCDA, true);
            if (!extra.isEmpty()) g.text(client.font, extra, x + 8, y + 46, 0xFF9A9AB0, true);
        }
        g.pose().popMatrix();
    }

    /** Карточка с головой игрока по его скину; у мобов вместо головы первая буква. */
    private static void headCard(GuiGraphicsExtractor g, Minecraft client, LivingEntity entity, String name,
                                 float health, int slide) {
        String hp = String.format(Locale.ROOT, "%.1f HP", entity == null ? 20f : entity.getHealth());
        String extra = details(client, entity);
        int w = Math.max(160, client.font.width(name) + client.font.width(hp) + 66);
        w = Math.max(w, client.font.width(extra) + 58);
        int h = 48;
        int[] b = Hud.at(g, Config.TARGET, w, h);
        int x = b[0] + slide, y = b[1];
        int accent = Config.color(0);
        Draw.round(g, x, y, w, h, S.i("ui.alpha") << 24);

        // неоновый ореол вокруг головы
        for (int i = 3; i > 0; i--) {
            Draw.round(g, x + 8 - i, y + 8 - i, 32 + i * 2, 32 + i * 2, (70 - i * 18) << 24 | accent);
        }
        face(g, client, entity, name, x + 8, y + 8, 32);

        int textY = extra.isEmpty() ? y + 13 : y + 8;
        g.text(client.font, name, x + 48, textY, 0xFFFFFFFF, true);
        g.text(client.font, hp, x + w - 8 - client.font.width(hp), textY, 0xFFFFC4E6, true);
        if (!extra.isEmpty()) g.text(client.font, extra, x + 48, y + 20, 0xFF9A9AB0, true);

        // полоска здоровья: цветной ореол и белое ядро
        int barX = x + 48, barY = y + 32, full = w - 56, fill = Math.round(full * health);
        g.fill(barX, barY, barX + full, barY + 4, 0x30FFFFFF);
        if (fill > 0) {
            g.fill(barX - 1, barY - 2, barX + fill + 1, barY + 6, 0x28000000 | accent);
            g.fill(barX, barY - 1, barX + fill, barY + 5, 0x50000000 | accent);
            g.fill(barX, barY, barX + fill, barY + 4, 0xFF000000 | accent);
            g.fill(barX, barY + 1, barX + fill, barY + 2, 0xC0FFFFFF);
        }
        g.pose().popMatrix();
    }

    /** x смещён на анимацию появления; health — плавная доля здоровья 0..1. */
    static void target(GuiGraphicsExtractor g, Minecraft client, LivingEntity entity, String name,
                       float health, int slide) {
        int style = S.i("panel.style");
        if (style == 6) {
            headCard(g, client, entity, name, health, slide);
            return;
        }
        if (style >= 7) {
            neonCard(g, client, entity, name, health, slide, style);
            return;
        }
        String hp = String.format(Locale.ROOT, "%.1f HP", entity == null ? 20f : entity.getHealth());
        String extra = details(client, entity);
        int w = Math.max(130, client.font.width(name) + client.font.width(hp) + 30);
        w = Math.max(w, client.font.width(extra) + 20);
        int h = switch (style) {
            case 1 -> 20;
            case 2 -> 44;
            case 4 -> 34;
            default -> 32;
        };
        if (!extra.isEmpty()) h += 11;
        int[] b = Hud.at(g, Config.TARGET, w, h);
        int x = b[0] + slide, y = b[1];
        int accent = 0xFF000000 | Config.color(0);
        int bar = Math.round((w - 16) * health);
        // цвет здоровья: от красного к зелёному
        int hue = 0xFF000000 | java.awt.Color.HSBtoRGB(health / 3f, 0.7f, 1f) & 0xFFFFFF;

        if (style == 3) {
            for (int i = 3; i > 0; i--) {
                Draw.round(g, x - i, y - i, w + i * 2, h + i * 2, (60 - i * 15) << 24 | Config.color(0));
            }
        }
        Draw.round(g, x, y, w, h, style == 3 ? 0xE6101018 : S.i("ui.alpha") << 24);
        switch (style) {
            case 1 -> {
                g.fill(x + 3, y + h - 2, x + 3 + Math.round((w - 6) * health), y + h, hue);
                g.text(client.font, name, x + 7, y + 6, 0xFFFFFFFF, true);
                g.text(client.font, hp, x + w - 7 - client.font.width(hp), y + 6, hue, true);
            }
            case 2 -> {
                // квадрат с первой буквой вместо портрета
                Draw.round(g, x + 5, y + 5, 30, 30, accent);
                g.centeredText(client.font, name.isEmpty() ? "?" : name.substring(0, 1), x + 20, y + 16, 0xFF101018);
                g.text(client.font, name, x + 41, y + 8, 0xFFFFFFFF, true);
                g.text(client.font, hp, x + 41, y + 20, 0xFFB8B8C8, true);
                g.fill(x + 41, y + 33, x + w - 8, y + 36, 0x40FFFFFF);
                g.fill(x + 41, y + 33, x + 41 + Math.round((w - 49) * health), y + 36, hue);
            }
            case 4 -> {
                String percent = Math.round(health * 100) + "%";
                g.text(client.font, name, x + 8, y + 7, 0xFFFFFFFF, true);
                g.text(client.font, hp, x + 8, y + 20, 0xFFB8B8C8, true);
                g.pose().pushMatrix();
                g.pose().translate(x + w - 8 - client.font.width(percent) * 2, y + 9);
                g.pose().scale(2, 2);
                g.text(client.font, percent, 0, 0, hue, true);
                g.pose().popMatrix();
            }
            default -> {
                g.text(client.font, name, x + 8, y + 8, 0xFFFFFFFF, true);
                g.text(client.font, hp, x + w - 8 - client.font.width(hp), y + 8, 0xFFB8B8C8, true);
                if (style == 5) {
                    int step = (w - 16) / 10;
                    for (int i = 0; i < 10; i++) {
                        int color = i < Math.ceil(health * 10) ? hue : 0x40FFFFFF;
                        g.fill(x + 8 + i * step, y + 22, x + 8 + i * step + step - 2, y + 27, color);
                    }
                } else {
                    g.fill(x + 8, y + 23, x + w - 8, y + 25, 0x40FFFFFF);
                    if (bar > 0) Draw.gradient(g, x + 8, y + 23, bar, style == 3 ? 4 : 2);
                }
            }
        }
        if (!extra.isEmpty()) g.text(client.font, extra, x + 8, y + h - 12, 0xFF9A9AB0, true);
        g.pose().popMatrix();
    }
}
