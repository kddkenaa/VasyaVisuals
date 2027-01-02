package vasya.visuals;

import java.util.ArrayList;

/**
 * Мягкое свечение без наложений: яркость зависит только от расстояния до фигуры.
 * Все координаты относительно камеры, код не зависит от Minecraft.
 */
final class Glow {
    interface Sink { void vertex(double x, double y, double z, int argb); }

    // расстояние от середины (в толщинах), прозрачность, доля белого
    private static final double[] AT = {0, 0.45, 1.0, 1.7, 3.0, 4.6, 6.5};
    private static final double[] ALPHA = {1, 1, 0.85, 0.52, 0.22, 0.07, 0};
    private static final double[] WHITE = {1, 0.88, 0.22, 0, 0, 0, 0};

    /** spread растягивает только ореол, сердцевина остаётся той же толщины. */
    private static double stop(int i, double spread) {
        return AT[i] <= 1 ? AT[i] : 1 + (AT[i] - 1) * spread;
    }

    private static int shade(double d, double spread, int rgb, double alpha) {
        int last = AT.length - 1;
        if (d >= stop(last, spread)) return rgb;
        int i = 0;
        while (d > stop(i + 1, spread)) i++;
        double k = (d - stop(i, spread)) / (stop(i + 1, spread) - stop(i, spread));
        return argb(rgb, alpha * mix(ALPHA[i], ALPHA[i + 1], k), mix(WHITE[i], WHITE[i + 1], k));
    }

    private static int argb(int rgb, double alpha, double white) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        r += (int) ((255 - r) * white);
        g += (int) ((255 - g) * white);
        b += (int) ((255 - b) * white);
        return (int) (Math.max(0, Math.min(1, alpha)) * 255) << 24 | r << 16 | g << 8 | b;
    }

    private static double mix(double a, double b, double k) { return a + (b - a) * k; }

    private static void put(Sink s, double[] c, double[] u, double[] v, double x, double y, int color) {
        s.vertex(c[0] + u[0] * x + v[0] * y, c[1] + u[1] * x + v[1] * y, c[2] + u[2] * x + v[2] * y, color);
    }

    /** Линии сетки: часто поперёк плеча и у его конца, редко между ними. */
    private static double[] lines(double arm, double width, double spread) {
        var raw = new ArrayList<Double>();
        for (int i = 0; i < AT.length; i++) {
            double d = stop(i, spread) * width;
            for (double at : new double[]{0, -arm}) {
                raw.add(at + d);
                raw.add(at - d);
            }
        }
        for (int i = 1; i < 6; i++) raw.add(-arm * i / 6);
        double low = -arm - stop(AT.length - 1, spread) * width, high = stop(AT.length - 1, spread) * width;
        return raw.stream().mapToDouble(Double::doubleValue).filter(x -> x >= low && x <= high).sorted().distinct().toArray();
    }

    /** Уголок: вершина в corner, плечи идут против осей u и v. */
    static void corner(Sink s, double[] corner, double[] u, double[] v, double arm, double width,
                       double spread, int rgb, double alpha) {
        double[] grid = lines(arm, width, spread);
        int n = grid.length;
        int[][] color = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                double x = grid[i], y = grid[j];
                double a = Math.hypot(x - Math.max(-arm, Math.min(0, x)), y);
                double b = Math.hypot(x, y - Math.max(-arm, Math.min(0, y)));
                color[i][j] = shade(Math.min(a, b) / width, spread, rgb, alpha);
            }
        }
        for (int i = 0; i + 1 < n; i++) {
            for (int j = 0; j + 1 < n; j++) {
                int a = color[i][j], b = color[i + 1][j], c = color[i + 1][j + 1], d = color[i][j + 1];
                if (((a | b | c | d) >>> 24) == 0) continue;
                put(s, corner, u, v, grid[i], grid[j], a);
                put(s, corner, u, v, grid[i + 1], grid[j], b);
                put(s, corner, u, v, grid[i + 1], grid[j + 1], c);
                put(s, corner, u, v, grid[i], grid[j + 1], d);
                // обратная сторона, как у остальной геометрии
                put(s, corner, u, v, grid[i], grid[j + 1], d);
                put(s, corner, u, v, grid[i + 1], grid[j + 1], c);
                put(s, corner, u, v, grid[i + 1], grid[j], b);
                put(s, corner, u, v, grid[i], grid[j], a);
            }
        }
    }

    /** Круглый огонёк с тем же переходом цвета. */
    static void orb(Sink s, double[] c, double[] u, double[] v, double width, double spread, int rgb, double alpha) {
        int steps = 20;
        for (int ring = 0; ring + 1 < AT.length; ring++) {
            double r0 = stop(ring, spread) * width, r1 = stop(ring + 1, spread) * width;
            int c0 = shade(stop(ring, spread), spread, rgb, alpha), c1 = shade(stop(ring + 1, spread), spread, rgb, alpha);
            for (int i = 0; i < steps; i++) {
                double p = Math.PI * 2 * i / steps, q = Math.PI * 2 * (i + 1) / steps;
                double[] x = {Math.cos(p) * r0, Math.cos(p) * r1, Math.cos(q) * r1, Math.cos(q) * r0};
                double[] y = {Math.sin(p) * r0, Math.sin(p) * r1, Math.sin(q) * r1, Math.sin(q) * r0};
                int[] col = {c0, c1, c1, c0};
                for (int k = 0; k < 4; k++) put(s, c, u, v, x[k], y[k], col[k]);
                for (int k = 3; k >= 0; k--) put(s, c, u, v, x[k], y[k], col[k]);
            }
        }
    }

    /** Цельный тающий хвост: points[0] у головы. */
    static void tail(Sink s, double[][] points, double width, double spread, int rgb, double alpha) {
        ribbon(s, points, width, spread, rgb, alpha, true);
    }

    /** Гладкая светящаяся линия; taper сужает и гасит её к концу. */
    static void ribbon(Sink s, double[][] points, double width, double spread, int rgb, double alpha, boolean taper) {
        int n = points.length;
        double[][] side = new double[n][];
        for (int i = 0; i < n; i++) {
            double[] a = points[Math.max(0, i - 1)], b = points[Math.min(n - 1, i + 1)], p = points[i];
            double tx = b[0] - a[0], ty = b[1] - a[1], tz = b[2] - a[2];
            double x = ty * p[2] - tz * p[1], y = tz * p[0] - tx * p[2], z = tx * p[1] - ty * p[0];
            double len = Math.sqrt(x * x + y * y + z * z);
            side[i] = len < 1e-9 ? new double[]{0, 0, 0} : new double[]{x / len, y / len, z / len};
        }
        for (int i = 0; i + 1 < n; i++) {
            double k0 = taper ? 1 - i / (double) (n - 1) : 1, k1 = taper ? 1 - (i + 1) / (double) (n - 1) : 1;
            for (int sign = -1; sign <= 1; sign += 2) {
                for (int ring = 0; ring + 1 < AT.length; ring++) {
                    double d0 = stop(ring, spread), d1 = stop(ring + 1, spread);
                    double[][] q = {
                            offset(points[i], side[i], sign * d0 * width * (0.25 + 0.75 * k0)),
                            offset(points[i + 1], side[i + 1], sign * d0 * width * (0.25 + 0.75 * k1)),
                            offset(points[i + 1], side[i + 1], sign * d1 * width * (0.25 + 0.75 * k1)),
                            offset(points[i], side[i], sign * d1 * width * (0.25 + 0.75 * k0))};
                    int[] col = {shade(d0, spread, rgb, alpha * k0), shade(d0, spread, rgb, alpha * k1),
                            shade(d1, spread, rgb, alpha * k1), shade(d1, spread, rgb, alpha * k0)};
                    for (int j = 0; j < 4; j++) s.vertex(q[j][0], q[j][1], q[j][2], col[j]);
                    for (int j = 3; j >= 0; j--) s.vertex(q[j][0], q[j][1], q[j][2], col[j]);
                }
            }
        }
    }

    private static double[] offset(double[] p, double[] side, double d) {
        return new double[]{p[0] + side[0] * d, p[1] + side[1] * d, p[2] + side[2] * d};
    }
}
