package vasya.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Боковое меню: вкладки, ползунки, переключатели и перетаскивание HUD. Мир виден за меню. */
final class MenuScreen extends Screen {
    private static final int TABS = 82, LIST = 200, ROW = 16, TOP = 12;
    private static int tab;
    private static int scroll;

    // приходят из событий экрана: опрос mouseHandler при открытом меню не работает
    private boolean mouseDown;
    private boolean mouseClick;
    private boolean editing;
    private int dragging = -1;
    private S.Opt sliding;
    private int grabX, grabY;

    MenuScreen() {
        super(Component.literal("VasyaVisuals"));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // без затемнения и размытия: настройки видно сразу в игре
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        boolean down = mouseDown;
        boolean clicked = mouseClick;
        mouseClick = false;
        if (!down && !clicked) sliding = null;
        if (editing) {
            editor(g, mouseX, mouseY, down, clicked);
        } else {
            menu(g, mouseX, mouseY, clicked);
        }
    }

    private int left() {
        return Config.panelRight ? width - TABS - LIST - 10 : 6;
    }

    private int rows() {
        return Math.max(1, (height - TOP * 2 - 44) / ROW);
    }

    /** Названия вкладок: "Функции" плюс страницы настроек. */
    private static List<String> titles() {
        var titles = new ArrayList<String>();
        titles.add("Функции");
        for (var page : S.PAGES) titles.add(page.title());
        return titles;
    }

    private int size() {
        return tab == 0 ? Config.NAMES.length : S.PAGES.get(tab - 1).opts().size();
    }

    private void menu(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean clicked) {
        int x = left(), listX = x + TABS + 4;
        int visible = rows();
        int h = visible * ROW + 44;
        Draw.round(g, x, TOP, TABS, h, 0xF4111119);
        Draw.round(g, listX, TOP, LIST, h, 0xF0111119);
        Draw.gradient(g, x + 3, TOP, TABS - 6, 2);
        Draw.gradient(g, listX + 3, TOP, LIST - 6, 2);
        g.centeredText(font, "VasyaVisuals", x + TABS / 2, TOP + 8, 0xFF000000 | Config.color(0));

        var titles = titles();
        for (int i = 0; i < titles.size(); i++) {
            int y = TOP + 22 + i * ROW;
            boolean hover = inside(mouseX, mouseY, x, y, TABS, ROW);
            if (i == tab) g.fill(x + 2, y, x + TABS - 2, y + ROW, 0x40000000 | Config.color(0));
            else if (hover) g.fill(x + 2, y, x + TABS - 2, y + ROW, 0x20FFFFFF);
            g.text(font, titles.get(i), x + 7, y + 4, i == tab ? 0xFFFFFFFF : 0xFFA0A0AC, false);
            if (hover && clicked && tab != i) {
                tab = i;
                scroll = 0;
                ViewModel.stopPreview();
                return;
            }
        }

        g.text(font, titles.get(tab), listX + 8, TOP + 8, 0xFFFFFFFF, true);
        scroll = Math.clamp(scroll, 0, Math.max(0, size() - visible));
        for (int row = 0; row < visible && row + scroll < size(); row++) {
            int y = TOP + 22 + row * ROW;
            boolean hover = inside(mouseX, mouseY, listX, y, LIST, ROW);
            if (hover) g.fill(listX + 2, y, listX + LIST - 2, y + ROW, 0x18FFFFFF);
            if (tab == 0) {
                int id = row + scroll;
                boolean on = Config.enabled[id];
                g.text(font, Config.NAMES[id], listX + 8, y + 4, on ? 0xFFFFFFFF : 0xFF80808C, false);
                toggle(g, listX + LIST - 28, y, on);
                if (hover && clicked) Config.enabled[id] = !on;
            } else {
                option(g, S.PAGES.get(tab - 1).opts().get(row + scroll), listX, y, mouseX, hover, clicked);
            }
        }
        if (size() > visible) {
            int track = visible * ROW, bar = Math.max(8, track * visible / size());
            int by = TOP + 22 + (track - bar) * scroll / (size() - visible);
            g.fill(listX + LIST - 3, by, listX + LIST - 1, by + bar, 0xFF000000 | Config.color(0));
        }

        int y = TOP + h - 19;
        if (button(g, listX + 4, y, 72, "Тема: " + Config.THEME_NAMES[Config.theme], mouseX, mouseY) && clicked) {
            Config.theme = (Config.theme + 1) % Config.THEME_NAMES.length;
        }
        if (button(g, listX + 79, y, 70, "Двигать HUD", mouseX, mouseY) && clicked) editing = true;
        if (button(g, listX + 152, y, 44, "Готово", mouseX, mouseY) && clicked) onClose();
        if (button(g, x + 4, y, TABS - 8, Config.panelRight ? "◀ Влево" : "Вправо ▶", mouseX, mouseY) && clicked) {
            Config.panelRight = !Config.panelRight;
        }
    }

    private void option(GuiGraphicsExtractor g, S.Opt o, int x, int y, int mouseX, boolean hover, boolean clicked) {
        if (o.action != null) {
            Draw.round(g, x + 6, y + 1, LIST - 12, ROW - 2, hover ? 0xFF2E2E42 : 0xFF1E1E2C);
            g.centeredText(font, o.name, x + LIST / 2, y + 4, 0xFFFFFFFF);
            if (hover && clicked) o.action.run();
            return;
        }
        g.text(font, o.name, x + 8, y + 4, o.value == o.def ? 0xFFB8B8C4 : 0xFFFFFFFF, false);
        // клик по названию сбрасывает значение
        if (hover && clicked && mouseX < x + 112) o.value = o.def;
        int cx = x + 120, cw = LIST - 128;
        if (o.choices != null) {
            if (o.choices == S.ON_OFF) {
                toggle(g, x + LIST - 28, y, o.value >= 0.5f);
                if (hover && clicked && mouseX >= x + 112) o.value = o.value >= 0.5f ? 0 : 1;
                return;
            }
            g.centeredText(font, "< " + o.choices[Math.round(o.value)] + " >", cx + cw / 2, y + 4,
                    0xFF000000 | Config.color(0));
            if (hover && clicked && mouseX >= x + 112) {
                int step = mouseX < cx + cw / 2 ? -1 : 1;
                o.value = Math.floorMod(Math.round(o.value) + step, o.choices.length);
            }
            return;
        }
        if (hover && clicked && mouseX >= x + 112) sliding = o;
        if (sliding == o) {
            float part = Math.clamp((mouseX - cx) / (float) cw, 0f, 1f);
            float raw = o.min + part * (o.max - o.min);
            o.value = Math.clamp(Math.round(raw / o.step) * o.step, o.min, o.max);
        }
        float part = (o.value - o.min) / (o.max - o.min);
        g.fill(cx, y + 13, cx + cw, y + 14, 0x50FFFFFF);
        g.fill(cx, y + 13, cx + (int) (cw * part), y + 14, 0xFF000000 | Config.color(0));
        g.fill(cx + (int) (cw * part) - 1, y + 11, cx + (int) (cw * part) + 2, y + 16, 0xFFFFFFFF);
        String text = o.step >= 1 ? String.valueOf(Math.round(o.value))
                : String.format(Locale.ROOT, o.step < 0.01f ? "%.3f" : "%.2f", o.value);
        g.centeredText(font, text, cx + cw / 2, y + 2, 0xFFFFFFFF);
    }

    private static void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
        Draw.round(g, x, y + 4, 16, 8, on ? 0xFF000000 | Config.color(0) : 0xFF33333F);
        int knob = x + (on ? 9 : 1);
        g.fill(knob, y + 5, knob + 6, y + 11, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
        mouseDown = true;
        mouseClick = true;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) mouseDown = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scroll -= (int) Math.signum(vertical) * 2;
        return true;
    }

    private void editor(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean down, boolean clicked) {
        Hud.editing = true;
        g.centeredText(font, "Тащи элементы мышкой", width / 2, height / 2 - 30, 0xFFFFFFFF);
        if (button(g, width / 2 - 103, height / 2 - 14, 100, "Сбросить", mouseX, mouseY) && clicked) {
            Config.resetPositions();
        }
        if (button(g, width / 2 + 3, height / 2 - 14, 100, "Назад", mouseX, mouseY) && clicked) {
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
            if (clicked && dragging < 0 && inside(mouseX, mouseY, b[0], b[1], b[2], b[3])) {
                dragging = id;
                grabX = mouseX - b[0];
                grabY = mouseY - b[1];
            }
        }
        if (!down) dragging = -1;
        if (dragging >= 0) {
            int[] b = Hud.bounds[dragging];
            Config.posX[dragging] = Math.clamp((mouseX - grabX) / (float) Math.max(1, width - b[2]), 0f, 1f);
            Config.posY[dragging] = Math.clamp((mouseY - grabY) / (float) Math.max(1, height - b[3]), 0f, 1f);
        }
    }

    private boolean button(GuiGraphicsExtractor g, int x, int y, int w, String text, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, w, 16);
        Draw.round(g, x, y, w, 16, hover ? 0xF02E2E42 : 0xF01E1E2C);
        g.centeredText(font, text, x + w / 2, y + 4, 0xFFFFFFFF);
        return hover;
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public void removed() {
        Hud.editing = false;
        ViewModel.stopPreview();
        Config.save();
    }
}
