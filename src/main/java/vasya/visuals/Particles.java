package vasya.visuals;

import java.util.Random;
import java.util.function.IntFunction;

/** Неоновые партиклы удара и китайская шляпа. Координаты относительно камеры. */
final class Particles {
    static final String[] KINDS = {"искры", "звёзды", "сердечки", "огоньки"};

    static void burst(Glow.Sink s, double[] c, double[] right, double[] up, int kind, int count, double size,
                      double spread, float t, long seed, IntFunction<Integer> color, double alpha, double glow) {
        Random r = new Random(seed);
        double fade = 1 - (double) t * t;
        if (t < 0.25f) Glow.orb(s, c, right, up, 0.09 * size, glow, color.apply(0), alpha * (1 - t * 4));
        for (int i = 0; i < count; i++) {
            // равномерно по сфере
            double y = r.nextDouble() * 2 - 1, a = r.nextDouble() * Math.PI * 2, flat = Math.sqrt(1 - y * y);
            double[] dir = {Math.cos(a) * flat, y, Math.sin(a) * flat};
            double speed = (0.55 + r.nextDouble() * 0.65) * spread, own = 0.75 + r.nextDouble() * 0.5;
            double turn = r.nextDouble() * Math.PI * 2;
            int rgb = color.apply(i);
            double[] p = at(c, dir, speed, kind, t);
            switch (kind) {
                case 1 -> {
                    double big = 0.13 * size * own * Math.sin(Math.min(1, t * 3) * Math.PI / 2) * (1 - t * 0.6);
                    for (int ray = 0; ray < 4; ray++) {
                        double q = turn + t * 3 + ray * Math.PI / 2, len = ray % 2 == 0 ? big : big * 0.65;
                        double[][] line = new double[5][];
                        for (int k = 0; k < 5; k++) line[k] = move(p, right, up, Math.cos(q) * len * k / 4, Math.sin(q) * len * k / 4);
                        Glow.ribbon(s, line, 0.012 * size, glow * 0.7, rgb, alpha * fade, true);
                    }
                }
                case 2 -> {
                    double big = 0.0055 * size * own * (0.6 + 0.4 * Math.min(1, t * 4));
                    double[][] heart = new double[25][];
                    for (int k = 0; k <= 24; k++) {
                        double h = Math.PI * 2 * k / 24;
                        double x = 16 * Math.pow(Math.sin(h), 3);
                        double v = 13 * Math.cos(h) - 5 * Math.cos(2 * h) - 2 * Math.cos(3 * h) - Math.cos(4 * h);
                        heart[k] = move(p, right, up, x * big, v * big);
                    }
                    Glow.ribbon(s, heart, 0.01 * size, glow * 0.7, rgb, alpha * fade, false);
                }
                case 3 -> Glow.orb(s, p, right, up, 0.03 * size * own, glow * 0.8, rgb, alpha * fade);
                default -> {
                    double[][] line = new double[7][];
                    for (int k = 0; k < 7; k++) line[k] = at(c, dir, speed, kind, Math.max(0, t - k * 0.035f));
                    Glow.ribbon(s, line, 0.014 * size * own, glow * 0.7, rgb, alpha * fade, true);
                    Glow.orb(s, p, right, up, 0.017 * size * own, glow * 0.6, rgb, alpha * fade);
                }
            }
        }
    }

    /** Искры падают по дуге, огоньки и сердечки всплывают. */
    private static double[] at(double[] c, double[] dir, double speed, int kind, float t) {
        double out = (1 - Math.pow(1 - t, 3)) * speed;
        double lift = kind == 0 ? -0.9 * t * t : kind == 1 ? 0 : 0.6 * t * t;
        return new double[]{c[0] + dir[0] * out, c[1] + dir[1] * out + lift, c[2] + dir[2] * out};
    }

    private static double[] move(double[] p, double[] right, double[] up, double x, double y) {
        return new double[]{p[0] + right[0] * x + up[0] * y, p[1] + right[1] * x + up[1] * y, p[2] + right[2] * x + up[2] * y};
    }

    /** Конус: прозрачные грани, неоновый край и спицы. brim — середина нижнего круга. */
    static void hat(Glow.Sink s, double[] brim, double radius, double height, double spin, IntFunction<Integer> color,
                    double alpha, double glow) {
        int steps = 48;
        double[] top = {brim[0], brim[1] + height, brim[2]};
        double[][] rim = new double[steps + 1][];
        for (int i = 0; i <= steps; i++) {
            double a = spin + Math.PI * 2 * i / steps;
            rim[i] = new double[]{brim[0] + Math.cos(a) * radius, brim[1], brim[2] + Math.sin(a) * radius};
        }
        for (int i = 0; i < steps; i++) {
            int rgb = color.apply(i < steps / 2 ? i : steps - i);
            int edge = (int) (alpha * 150) << 24 | rgb, peak = (int) (alpha * 50) << 24 | rgb;
            double[][] q = {top, rim[i], rim[i + 1], top};
            int[] col = {peak, edge, edge, peak};
            for (int k = 0; k < 4; k++) s.vertex(q[k][0], q[k][1], q[k][2], col[k]);
            for (int k = 3; k >= 0; k--) s.vertex(q[k][0], q[k][1], q[k][2], col[k]);
        }
        Glow.ribbon(s, rim, 0.012, glow * 0.8, color.apply(0), alpha, false);
        for (int i = 0; i < steps; i += 6) {
            Glow.ribbon(s, new double[][]{top, rim[i]}, 0.003, glow * 0.6, color.apply(i), alpha * 0.55, false);
        }
        Glow.orb(s, top, new double[]{1, 0, 0}, new double[]{0, 1, 0}, 0.018, glow * 0.7, color.apply(0), alpha);
    }
}
