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

    /** Тонкая полупрозрачная панель с маленькой цветной чертой слева. */
    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        round(g, x, y, w, h, S.i("ui.alpha") << 24);
        g.fill(x, y + 5, x + 1, y + h - 5, 0xFF000000 | Config.color(0));
    }
}
