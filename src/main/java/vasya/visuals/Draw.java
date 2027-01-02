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

    /** Гладкое кольцо: part (0..1) цветом color, остальное цветом rest. thick = r даёт круг. */
    static void ring(GuiGraphicsExtractor g, int cx, int cy, int r, int thick, float part, int color, int rest) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(0.5f, 0.5f);
        int out = r * 2, in = (r - thick) * 2;
        for (int y = -out; y < out; y++) {
            int start = -out, current = 0;
            for (int x = -out; x <= out; x++) {
                float px = x + 0.5f, py = y + 0.5f, d = px * px + py * py;
                int c = 0;
                if (x < out && d <= out * out && d >= in * in) {
                    double turn = Math.atan2(px, -py) / (Math.PI * 2);
                    c = (turn < 0 ? turn + 1 : turn) <= part ? color : rest;
                }
                // соседние точки одного цвета рисуются одной полосой
                if (c != current) {
                    if (current != 0) g.fill(start, y, x, y + 1, current);
                    start = x;
                    current = c;
                }
            }
        }
        g.pose().popMatrix();
    }

    /** Капсула с круглыми краями; рисуется только часть шириной clip. */
    static void capsule(GuiGraphicsExtractor g, int x, int y, int w, int h, int clip, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.5f, 0.5f);
        float r = h;
        for (int row = 0; row < h * 2; row++) {
            float dy = row + 0.5f - r;
            int inset = Math.round(r - (float) Math.sqrt(Math.max(0, r * r - dy * dy)));
            int to = Math.min(w * 2 - inset, clip * 2);
            if (to > inset) g.fill(inset, row, to, row + 1, color);
        }
        g.pose().popMatrix();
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
