package vasya.visuals;

import net.minecraft.client.gui.GuiGraphicsExtractor;

final class Draw {
    /** Прямоугольник со скруглёнными углами. */
    static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        int[] inset = {3, 1, 1};
        for (int i = 0; i < 3; i++) {
            g.fill(x + inset[i], y + i, x + w - inset[i], y + i + 1, color);
            g.fill(x + inset[i], y + h - i - 1, x + w - inset[i], y + h - i, color);
        }
        g.fill(x, y + 3, x + w, y + h - 3, color);
    }

    /** Горизонтальная переливающаяся полоса. */
    static void gradient(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        for (int i = 0; i < w; i += 2) {
            g.fill(x + i, y, x + Math.min(i + 2, w), y + h, 0xFF000000 | Config.color(i / 300f));
        }
    }

    /** Вид фона элемента, который рисуется сейчас. */
    static int style;

    /** Тонкая полупрозрачная панель с маленькой цветной чертой слева. */
    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (style == 2) return;
        if (style == 3) {
            int c = 0xFF000000 | Config.color(0);
            round(g, x, y, w, h, S.i("ui.alpha") << 23);
            g.fill(x + 3, y, x + w - 3, y + 1, c);
            g.fill(x + 3, y + h - 1, x + w - 3, y + h, c);
            g.fill(x, y + 3, x + 1, y + h - 3, c);
            g.fill(x + w - 1, y + 3, x + w, y + h - 3, c);
            return;
        }
        round(g, x, y, w, h, style == 1 ? 0xE0101018 : S.i("ui.alpha") << 24);
        g.fill(x, y + 5, x + 1, y + h - 5, 0xFF000000 | Config.color(0));
    }
}
