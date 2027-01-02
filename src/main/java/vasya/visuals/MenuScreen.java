package vasya.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Меню в два уровня: окно с карточками функций и боковая панель настроек одной функции,
 * чтобы игра и руки были видны во время настройки.
 */
final class MenuScreen extends Screen {
    private static final int WIN_W = 420, WIN_H = 244, SIDE = 92, PANEL_W = 196;
    private static final int BG = 0xF20E0E16, CARD = 0xFF181824, CARD_HOVER = 0xFF232334, MUTED = 0xFF8C8C9E;

    // помнит место между открытиями
    private static int category;
    static S.Module opened;

    private final Map<Object, Float> anim = new HashMap<>();
    private boolean mouseDown, leftClick, rightClick, flipped;
    boolean editing;
    private int dragging = -1, grabX, grabY;
    private S.Opt sliding;
    private float scroll, slide;
    private float scale = 1;
    private int mx, my;
    private long lastFrame = System.currentTimeMillis();
    private float dt;

    private static String query = "";
    private EditBox search;
    private long switched = System.currentTimeMillis();

    @Override
    protected void init() {
        search = new EditBox(font, 0, 0, 120, 16, Component.literal("Поиск"));
        search.setHint(Component.literal("Поиск..."));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            scroll = 0;
            switched = System.currentTimeMillis();
        });
        search.visible = false;
        addWidget(search);
    }

    /** Ищет в названии, описании и названиях настроек. */
    private static boolean found(S.Module m) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if ((m.name + " " + m.desc).toLowerCase(Locale.ROOT).contains(q)) return true;
        for (var group : m.groups) {
            for (var o : group.opts) {
                if (o.name.toLowerCase(Locale.ROOT).contains(q)) return true;
            }
        }
        return false;
    }

    private boolean shows(S.Module m) {
        return query.isBlank() ? m.category == category : found(m);
    }

    MenuScreen() {
        super(Component.literal("VasyaVisuals"));
    }

    /** HUD под меню только мешает; виден, когда настраиваешь его или стиль. */
    boolean hidesHud() {
        return !editing && (opened == null || opened.category < 4);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // без размытия: изменения видно сразу
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        boolean searching = !editing && opened == null && S.i("ui.menu") != 3;
        search.visible = searching;
        content(g, mouseX, mouseY, delta);
        if (searching) {
            // поле стоит в шапке окна и уменьшается вместе с ним
            int w = Math.round(width / scale), h = Math.round(height / scale);
            search.setX(Math.round(((w - WIN_W) / 2 + WIN_W - 130) * scale));
            search.setY(Math.round(((h - WIN_H) / 2 + 9) * scale));
            search.setWidth(Math.round(120 * scale));
            search.extractRenderState(g, mouseX, mouseY, delta);
        }
        Extra.overlay(this, g);
    }

    private void content(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        boolean left = leftClick, right = rightClick;
        leftClick = rightClick = false;
        if (!mouseDown && !left) sliding = null;
        Config.theme = S.i("ui.theme");

        if (editing) {
            editor(g, mouseX, mouseY, left);
            return;
        }
        // меню само уменьшается, если окно игры маленькое
        scale = Math.min(1, Math.min((width - 8f) / WIN_W, (height - 8f) / WIN_H));
        mx = Math.round(mouseX / scale);
        my = Math.round(mouseY / scale);
        int w = Math.round(width / scale), h = Math.round(height / scale);
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);
        slide = approach(slide, 1, 14);
        int style = S.i("ui.menu");
        if (opened != null) panel(g, w, h, left, right);
        else if (style == 1) columnHome(g, w, h, left);
        else if (style == 2) tileHome(g, w, h, left);
        else if (style == 3) windowHome(g, w, h, left, right);
        else home(g, w, h, left);
        // быстрое переключение вида меню, чтобы сравнить все
        if (opened == null && chip(g, w / 2 - 55, h - 18, 110, "Вид: " + Config.MENU_STYLES[S.i("ui.menu")], false) && left) {
            S.set("ui.menu", (S.i("ui.menu") + 1) % Config.MENU_STYLES.length);
            scroll = 0;
            switched = System.currentTimeMillis();
            Config.save();
        }
        g.pose().popMatrix();
    }

    private float approach(float value, float goal, float speed) {
        return value + (goal - value) * Math.min(1, dt * speed);
    }

    private float animate(Object key, boolean on) {
        float value = approach(anim.getOrDefault(key, on ? 1f : 0f), on ? 1 : 0, 16);
        anim.put(key, value);
        return value;
    }

    private static int accent() {
        return 0xFF000000 | Config.color(0);
    }

    // ---------- окно с карточками ----------

    private void home(GuiGraphicsExtractor g, int w, int h, boolean left) {
        g.fill(0, 0, w, h, 0x50000000);
        int x = (w - WIN_W) / 2, y = (h - WIN_H) / 2 + Math.round((1 - slide) * 12);
        Draw.round(g, x, y, WIN_W, WIN_H, BG);
        Draw.gradient(g, x + 3, y, WIN_W - 6, 2);
        g.fill(x + SIDE, y + 10, x + SIDE + 1, y + WIN_H - 10, 0x20FFFFFF);

        g.text(font, "Vasya", x + 12, y + 13, 0xFFFFFFFF, true);
        g.text(font, "Visuals", x + 12 + font.width("Vasya"), y + 13, accent(), true);

        for (int i = 0; i < S.CATEGORIES.length; i++) {
            int cy = y + 34 + i * 22;
            boolean hover = inside(x + 6, cy, SIDE - 12, 19);
            float a = animate("cat" + i, i == category);
            if (a > 0.02f) Draw.round(g, x + 6, cy, SIDE - 12, 19, (int) (a * 60) << 24 | Config.color(0));
            else if (hover) Draw.round(g, x + 6, cy, SIDE - 12, 19, 0x18FFFFFF);
            g.fill(x + 6, cy + 5, x + 8, cy + 5 + Math.round(9 * a), accent());
            g.text(font, S.CATEGORIES[i], x + 14, cy + 6, i == category ? 0xFFFFFFFF : MUTED, false);
            if (hover && left && category != i) {
                category = i;
                scroll = 0;
                search.setValue("");
                switched = System.currentTimeMillis();
                return;
            }
        }
        if (chip(g, x + 6, y + WIN_H - 24, SIDE - 12, "Двигать HUD", false) && left) editing = true;

        int gx = x + SIDE + 10, gy = y + 32;
        int cardW = (WIN_W - SIDE - 26) / 2, cardH = 34;
        g.text(font, query.isBlank() ? S.CATEGORIES[category] : "Найдено", gx, y + 13, 0xFFFFFFFF, true);

        int count = 0;
        for (var m : S.MODULES) if (shows(m)) count++;
        int view = WIN_H - 40;
        scroll = Math.clamp(scroll, 0, Math.max(0, (count + 1) / 2 * (cardH + 5) - view));

        S.Module clickedCard = null;
        g.enableScissor(gx, gy, x + WIN_W - 6, gy + view);
        int n = 0;
        for (var m : S.MODULES) {
            if (!shows(m)) continue;
            int cx = gx + (n % 2) * (cardW + 6), cy = gy + n / 2 * (cardH + 5) - Math.round(scroll);
            // карточки выезжают по очереди
            float in = Math.clamp((System.currentTimeMillis() - switched - n * 25L) / 180f, 0f, 1f);
            cx += Math.round((1 - in) * (1 - in) * 40);
            n++;
            boolean hover = inside(cx, cy, cardW, cardH) && my >= gy && my < gy + view;
            boolean on = m.isOn();
            Draw.round(g, cx, cy, cardW, cardH, hover ? CARD_HOVER : CARD);
            float a = animate(m, on);
            g.fill(cx, cy + 6, cx + 2, cy + cardH - 6, on ? accent() : 0xFF3A3A4A);
            g.text(font, fit(m.name, cardW - 38), cx + 9, cy + 7, on || !m.switchable() ? 0xFFFFFFFF : MUTED, false);
            g.text(font, fit(m.desc, cardW - 16), cx + 9, cy + 20, MUTED, false);
            if (m.switchable()) toggle(g, cx + cardW - 24, cy + 5, a);
            if (hover && left) {
                if (m.switchable() && inside(cx + cardW - 30, cy, 30, 18)) m.toggle();
                else clickedCard = m;
            }
        }
        g.disableScissor();
        if (clickedCard != null) {
            opened = clickedCard;
            scroll = 0;
            slide = 0;
        }
    }

    // ---------- другие виды меню ----------

    private void pickCategory(int i) {
        category = i;
        scroll = 0;
        search.setValue("");
        switched = System.currentTimeMillis();
    }

    private void open(S.Module m) {
        opened = m;
        scroll = 0;
        slide = 0;
    }

    /** Общие окно и шапка для колонки и плиток. */
    private int[] window(GuiGraphicsExtractor g, int w, int h) {
        g.fill(0, 0, w, h, 0x50000000);
        int x = (w - WIN_W) / 2, y = (h - WIN_H) / 2 + Math.round((1 - slide) * 12);
        for (int i = 3; i > 0; i--) {
            Draw.round(g, x - i, y - i, WIN_W + i * 2, WIN_H + i * 2, (40 - i * 9) << 24 | Config.color(0));
        }
        Draw.round(g, x, y, WIN_W, WIN_H, BG);
        g.text(font, "Vasya", x + 12, y + 13, 0xFFFFFFFF, true);
        g.text(font, "Visuals", x + 12 + font.width("Vasya"), y + 13, accent(), true);
        return new int[]{x, y};
    }

    /** Выбранная кнопка: белая с тёмным текстом и свечением, читается при любой теме. */
    private boolean tab(GuiGraphicsExtractor g, int x, int y, int w, int h, String text, boolean selected) {
        boolean hover = inside(x, y, w, h);
        if (selected) {
            Draw.round(g, x - 2, y - 2, w + 4, h + 4, 0x50000000 | Config.color(0));
            Draw.round(g, x, y, w, h, 0xFFFFFFFF);
        } else {
            Draw.round(g, x, y, w, h, hover ? CARD_HOVER : CARD);
        }
        String label = fit(text, w - 2);
        g.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, selected ? 0xFF17101C : 0xFFE8E8F2, false);
        return hover;
    }

    /** Карточки в columns колонок: выключатель справа, клик по остальному открывает настройки. */
    private void cards(GuiGraphicsExtractor g, int gx, int gy, int width, int view, int columns, int cardH, boolean left) {
        int cardW = (width - (columns - 1) * 6) / columns, count = 0;
        for (var m : S.MODULES) if (shows(m)) count++;
        int lines = (count + columns - 1) / columns;
        scroll = Math.clamp(scroll, 0, Math.max(0, lines * (cardH + 6) - view));

        S.Module clicked = null;
        g.enableScissor(gx - 3, gy - 3, gx + width + 3, gy + view);
        int n = 0;
        for (var m : S.MODULES) {
            if (!shows(m)) continue;
            int cx = gx + (n % columns) * (cardW + 6), cy = gy + n / columns * (cardH + 6) - Math.round(scroll);
            float in = Math.clamp((System.currentTimeMillis() - switched - n * 25L) / 180f, 0f, 1f);
            cy += Math.round((1 - in) * (1 - in) * 20);
            n++;
            boolean hover = inside(cx, cy, cardW, cardH) && my >= gy && my < gy + view;
            boolean on = m.isOn();
            if (on) Draw.round(g, cx - 1, cy - 1, cardW + 2, cardH + 2, 0x90000000 | Config.color(0));
            Draw.round(g, cx, cy, cardW, cardH, hover ? CARD_HOVER : CARD);
            g.text(font, fit(m.name, cardW - 36), cx + 9, cy + 7, 0xFFFFFFFF, false);
            g.text(font, fit(m.desc, cardW - 18), cx + 9, cy + cardH - 13, MUTED, false);
            if (m.switchable()) toggle(g, cx + cardW - 24, cy + 6, animate(m, on));
            if (hover && left) {
                if (m.switchable() && inside(cx + cardW - 30, cy, 30, 20)) m.toggle();
                else clicked = m;
            }
        }
        g.disableScissor();
        if (clicked != null) open(clicked);
    }

    /** М1: разделы колонкой слева, карточки списком. */
    private void columnHome(GuiGraphicsExtractor g, int w, int h, boolean left) {
        int[] p = window(g, w, h);
        int x = p[0], y = p[1];
        for (int i = 0; i < S.CATEGORIES.length; i++) {
            if (tab(g, x + 10, y + 34 + i * 25, SIDE - 18, 20, S.CATEGORIES[i], i == category && query.isBlank()) && left) {
                pickCategory(i);
            }
        }
        if (chip(g, x + 10, y + WIN_H - 22, SIDE - 18, "Двигать HUD", false) && left) editing = true;
        cards(g, x + SIDE + 6, y + 34, WIN_W - SIDE - 16, WIN_H - 42, 1, 32, left);
    }

    /** М2: разделы вкладками сверху, крупные плитки. */
    private void tileHome(GuiGraphicsExtractor g, int w, int h, boolean left) {
        int[] p = window(g, w, h);
        int x = p[0], y = p[1];
        int tabW = (WIN_W - 20 - 6 * 3) / S.CATEGORIES.length;
        for (int i = 0; i < S.CATEGORIES.length; i++) {
            if (tab(g, x + 10 + i * (tabW + 3), y + 31, tabW, 18, S.CATEGORIES[i], i == category && query.isBlank()) && left) {
                pickCategory(i);
            }
        }
        if (chip(g, x + 96, y + 9, 80, "Двигать HUD", false) && left) editing = true;
        cards(g, x + 10, y + 56, WIN_W - 20, WIN_H - 64, 2, 52, left);
    }

    /** М3: окно на каждый раздел. ЛКМ включает, ПКМ открывает настройки. */
    private void windowHome(GuiGraphicsExtractor g, int w, int h, boolean left, boolean right) {
        int count = S.CATEGORIES.length, colW = 84, rowH = 16, tallest = 0;
        for (int i = 0; i < count; i++) {
            int rows = 0;
            for (var m : S.MODULES) if (m.category == i) rows++;
            tallest = Math.max(tallest, rows);
        }
        int total = count * colW + (count - 1) * 4, height = 24 + tallest * rowH + 4;
        // окна не помещаются: уменьшаем только их и пересчитываем мышь
        float fit = Math.min(1, Math.min((w - 8f) / total, (h - 40f) / height));
        g.fill(0, 0, w, h, 0x50000000);
        int realX = mx, realY = my;
        mx = Math.round(mx / fit);
        my = Math.round(my / fit);
        g.pose().pushMatrix();
        g.pose().scale(fit, fit);
        int x = (Math.round(w / fit) - total) / 2, y = 10;
        S.Module clicked = null;
        for (int i = 0; i < count; i++) {
            int cx = x + i * (colW + 4), rows = 0;
            for (var m : S.MODULES) if (m.category == i) rows++;
            Draw.round(g, cx, y, colW, 24 + rows * rowH + 4, BG);
            g.centeredText(font, S.CATEGORIES[i], cx + colW / 2, y + 7, 0xFFFFFFFF);
            g.fill(cx + 4, y + 18, cx + colW - 4, y + 22, 0x40000000 | Config.color(0));
            g.fill(cx + 4, y + 19, cx + colW - 4, y + 21, accent());
            g.fill(cx + 4, y + 19, cx + colW - 4, y + 20, 0xB0FFFFFF);
            int cy = y + 24;
            for (var m : S.MODULES) {
                if (m.category != i) continue;
                boolean hover = inside(cx + 3, cy, colW - 6, rowH - 1), on = m.isOn();
                if (on) Draw.round(g, cx + 3, cy, colW - 6, rowH - 1, 0x60000000 | Config.color(0));
                else if (hover) Draw.round(g, cx + 3, cy, colW - 6, rowH - 1, 0x20FFFFFF);
                g.text(font, fit(m.name, colW - 12), cx + 7, cy + 4, on || !m.switchable() ? 0xFFFFFFFF : MUTED, false);
                if (hover && right) clicked = m;
                if (hover && left) {
                    if (m.switchable()) m.toggle();
                    else clicked = m;
                }
                cy += rowH;
            }
        }
        g.pose().popMatrix();
        mx = realX;
        my = realY;
        g.centeredText(font, "ЛКМ: вкл/выкл   ПКМ: настройки", w / 2, h - 30, 0xFFC9CCDA);
        if (chip(g, w / 2 + 60, h - 18, 80, "Двигать HUD", false) && left) editing = true;
        if (clicked != null) open(clicked);
    }

    // ---------- боковая панель настроек ----------

    private void panel(GuiGraphicsExtractor g, int w, int h, boolean left, boolean right) {
        S.Module m = opened;
        // панель встаёт с противоположной стороны от настраиваемой руки
        boolean atRight = m.name.equals("Левая рука") ^ flipped;
        int height = h - 12;
        int x = atRight ? w - PANEL_W - 6 + Math.round((1 - slide) * 30) : 6 - Math.round((1 - slide) * 30);
        int y = 6;
        Draw.round(g, x, y, PANEL_W, height, BG);
        Draw.gradient(g, x + 3, y, PANEL_W - 6, 2);

        if (chip(g, x + 6, y + 8, 18, "<", false) && left) {
            back();
            return;
        }
        g.text(font, fit(m.name, PANEL_W - 88), x + 30, y + 12, 0xFFFFFFFF, true);
        if (chip(g, x + PANEL_W - 24, y + 8, 18, "⇄", false) && left) flipped = !flipped;
        if (m.switchable()) {
            toggle(g, x + PANEL_W - 46, y + 10, animate(m, m.isOn()));
            if (left && inside(x + PANEL_W - 50, y + 8, 24, 16)) m.toggle();
        }

        int top = y + 30, bottom = y + height - 18;
        int content = 0;
        g.enableScissor(x, top, x + PANEL_W, bottom);
        int cy = top - Math.round(scroll);
        boolean mouseIn = inside(x, top, PANEL_W, bottom - top);
        for (var group : m.groups) {
            boolean hover = mouseIn && inside(x + 6, cy, PANEL_W - 12, 16);
            Draw.round(g, x + 6, cy, PANEL_W - 12, 16, hover ? CARD_HOVER : CARD);
            g.text(font, group.title, x + 12, cy + 4, group.open ? accent() : 0xFFD0D0DC, false);
            g.text(font, group.open ? "−" : "+", x + PANEL_W - 18, cy + 4, MUTED, false);
            if (hover && left) group.open = !group.open;
            cy += 18;
            content += 18;
            if (!group.open) continue;

            int column = 0;
            for (var o : group.opts) {
                if (!o.visible.getAsBoolean()) continue;
                if (o.half) {
                    int cw = (PANEL_W - 24) / 2;
                    int cx = x + 10 + column * (cw + 4);
                    if (chip(g, cx, cy, cw, o.name, o.selected.getAsBoolean()) && mouseIn && left) o.action.run();
                    column ^= 1;
                    if (column == 0) {
                        cy += 18;
                        content += 18;
                    }
                    continue;
                }
                if (column == 1) {
                    column = 0;
                    cy += 18;
                    content += 18;
                }
                int used = row(g, o, x + 10, cy, PANEL_W - 20, mouseIn, left, right);
                cy += used;
                content += used;
            }
            if (column == 1) {
                cy += 18;
                content += 18;
            }
            cy += 4;
            content += 4;
        }
        g.disableScissor();
        scroll = Math.clamp(scroll, 0, Math.max(0, content - (bottom - top)));
        if (content > bottom - top) {
            int track = bottom - top, bar = Math.max(12, track * track / content);
            int by = top + Math.round((track - bar) * scroll / (content - track));
            g.fill(x + PANEL_W - 4, by, x + PANEL_W - 2, by + bar, accent());
        }
        g.centeredText(font, "ПКМ по настройке: сброс", x + PANEL_W / 2, y + height - 13, 0xFF6A6A7C);
    }

    /** Рисует одну настройку и возвращает занятую высоту. */
    private int row(GuiGraphicsExtractor g, S.Opt o, int x, int y, int w, boolean mouseIn,
                    boolean left, boolean right) {
        if (o.action != null) {
            if (chip(g, x, y, w, o.name, false) && mouseIn && left) o.action.run();
            return 19;
        }
        boolean toggle = o.choices == S.ON_OFF;
        int h = toggle || o.choices != null ? 18 : 22;
        boolean hover = mouseIn && inside(x, y, w, h);
        if (hover) Draw.round(g, x - 2, y, w + 4, h, 0x14FFFFFF);
        if (hover && right) o.value = o.def;
        int label = o.value == o.def ? 0xFFB4B4C4 : 0xFFFFFFFF;
        g.text(font, o.name, x + 2, y + 4, label, false);

        if (toggle) {
            toggle(g, x + w - 18, y + 1, animate(o, o.value >= 0.5f));
            if (hover && left) o.value = o.value >= 0.5f ? 0 : 1;
        } else if (o.choices != null) {
            int cw = 88, cx = x + w - cw;
            Draw.round(g, cx, y + 2, cw, 14, CARD);
            g.text(font, "<", cx + 4, y + 5, MUTED, false);
            g.text(font, ">", cx + cw - 9, y + 5, MUTED, false);
            g.centeredText(font, o.choices[Math.round(o.value)], cx + cw / 2, y + 5, accent());
            if (hover && left) {
                int step = inside(cx, y, cw / 2, h) ? -1 : 1;
                o.value = Math.floorMod(Math.round(o.value) + step, o.choices.length);
            }
        } else {
            if (hover && left) sliding = o;
            if (sliding == o) {
                float part = Math.clamp((mx - x) / (float) w, 0f, 1f);
                float raw = o.min + part * (o.max - o.min);
                o.value = Math.clamp(Math.round(raw / o.step) * o.step, o.min, o.max);
            }
            String text = o.step >= 1 ? String.valueOf(Math.round(o.value))
                    : String.format(Locale.ROOT, o.step < 0.01f ? "%.3f" : "%.2f", o.value);
            g.text(font, text, x + w - 2 - font.width(text), y + 4, accent(), false);
            int fill = Math.round(w * (o.value - o.min) / (o.max - o.min));
            g.fill(x, y + 17, x + w, y + 19, 0xFF2C2C3C);
            g.fill(x, y + 17, x + fill, y + 19, accent());
            g.fill(x + fill - 2, y + 15, x + fill + 2, y + 21, 0xFFFFFFFF);
        }
        return h;
    }

    // ---------- общие элементы ----------

    private boolean chip(GuiGraphicsExtractor g, int x, int y, int w, String text, boolean selected) {
        boolean hover = inside(x, y, w, 16);
        Draw.round(g, x, y, w, 16, selected ? 0xFF000000 | Config.color(0) : hover ? 0xFF34344A : CARD_HOVER);
        String label = fit(text, w - 4);
        // на яркой кнопке тёмный текст без тени, иначе буквы слипаются
        g.text(font, label, x + (w - font.width(label)) / 2, y + 4, selected ? 0xFF101018 : 0xFFFFFFFF, !selected);
        return hover;
    }

    private static void toggle(GuiGraphicsExtractor g, int x, int y, float a) {
        Draw.round(g, x, y, 18, 10, a > 0.5f ? accent() : 0xFF3A3A4A);
        int knob = x + 1 + Math.round(a * 8);
        g.fill(knob, y + 1, knob + 8, y + 9, 0xFFFFFFFF);
    }

    private String fit(String text, int max) {
        if (font.width(text) <= max) return text;
        while (text.length() > 1 && font.width(text + "..") > max) text = text.substring(0, text.length() - 1);
        return text + "..";
    }

    private boolean inside(int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void back() {
        opened = null;
        scroll = 0;
        slide = 0;
        ViewModel.stopPreview();
    }

    // ---------- ввод ----------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (search.visible && search.isMouseOver(event.x(), event.y())) {
            return super.mouseClicked(event, doubleClick);
        }
        setFocused(null);
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            mouseDown = true;
            leftClick = true;
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            rightClick = true;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) mouseDown = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (Extra.wheel(this, x, y, vertical)) return true;
        scroll -= (float) vertical * 20;
        return true;
    }

    private void editor(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean clicked) {
        Hud.editing = true;
        mx = mouseX;
        my = mouseY;
        g.centeredText(font, "Тащи элементы мышкой", width / 2, height / 2 - 30, 0xFFFFFFFF);
        if (chip(g, width / 2 - 103, height / 2 - 14, 100, "Сбросить", false) && clicked) Config.resetPositions();
        if (chip(g, width / 2 + 3, height / 2 - 14, 100, "Готово", false) && clicked) {
            editing = false;
            Hud.editing = false;
            Config.save();
            return;
        }
        for (int id = 0; id < Hud.bounds.length; id++) {
            int[] b = Hud.bounds[id];
            if (b[2] == 0) continue;
            g.fill(b[0], b[1], b[0] + b[2], b[1] + 1, 0xFFFFFFFF);
            g.fill(b[0], b[1] + b[3] - 1, b[0] + b[2], b[1] + b[3], 0xFFFFFFFF);
            if (clicked && dragging < 0 && inside(b[0], b[1], b[2], b[3])) {
                dragging = id;
                grabX = mouseX - b[0];
                grabY = mouseY - b[1];
            }
        }
        if (!mouseDown) dragging = -1;
        if (dragging >= 0) {
            int[] b = Hud.bounds[dragging];
            Config.posX[dragging] = Math.clamp((mouseX - grabX) / (float) Math.max(1, width - b[2]), 0f, 1f);
            Config.posY[dragging] = Math.clamp((mouseY - grabY) / (float) Math.max(1, height - b[3]), 0f, 1f);
        }
    }

    @Override
    public void removed() {
        Hud.editing = false;
        ViewModel.stopPreview();
        Config.save();
    }
}
