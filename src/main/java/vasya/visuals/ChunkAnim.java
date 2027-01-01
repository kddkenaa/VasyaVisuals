package vasya.visuals;

import java.util.Locale;

/** Анимации появления чанков: дописываются в вершинный шейдер Sodium. */
public final class ChunkAnim {
    static final String[] MODES = {"снизу", "сверху", "мостик", "пружина", "вихрь", "раскрытие", "волна"};
    // эта строка есть во всех версиях Sodium и не спрятана под #ifdef
    static final String ANCHOR = "gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(position, 1.0);";
    /** Настройки, с которыми шейдер загружен сейчас; null, пока Sodium его не запрашивал. */
    private static String applied;

    private static String settings() {
        return (Config.enabled[Config.CHUNKS] ? 1 : 0) + ":" + S.i("chunk.mode") + ":" + S.i("chunk.time") + ":" + S.i("chunk.height");
    }

    /** true один раз после изменения настроек: пора перезагрузить шейдеры. */
    static boolean needsReload() {
        if (applied == null || applied.equals(settings())) return false;
        applied = settings();
        return true;
    }

    public static String inject(String source) {
        if (source == null || !source.contains(ANCHOR) || !source.contains("u_SectionTimeInfo")
                || !source.contains("u_CurrentTime") || !source.contains("u_RegionID")) return source;
        applied = settings();
        if (!Config.enabled[Config.CHUNKS]) return source;
        return source.replace(ANCHOR, code(S.i("chunk.mode"), S.i("chunk.time"), S.i("chunk.height")) + ANCHOR);
    }

    static String code(int mode, int time, int height) {
        // всё считается для секции целиком, поэтому блоки не растягиваются и без щелей
        String move = switch (mode) {
            case 1 -> "position.y += va_left * va_h;";
            case 2 -> "position += vec3(-va_dir.x * 24.0, -va_h * 0.5, -va_dir.y * 24.0) * va_left;";
            case 3 -> "float va_b = va_t - 1.0; position.y -= (1.0 - (1.0 + 2.70158 * va_b * va_b * va_b + 1.70158 * va_b * va_b)) * va_h * 0.5;";
            case 4 -> """
                    float va_a = va_left * 3.14159;
                    vec2 va_p = position.xz - va_center.xz;
                    position.xz = va_center.xz + vec2(va_p.x * cos(va_a) - va_p.y * sin(va_a), va_p.x * sin(va_a) + va_p.y * cos(va_a));
                    position.y -= va_left * va_h;""";
            case 5 -> "position = va_center + (position - va_center) * (1.0 - va_left);";
            default -> "position.y -= va_left * va_h;";
        };
        String delay = mode == 6 ? "float((_draw_id >> 5u & 7u) + (_draw_id >> 2u & 7u)) * 0.07" : "0.0";
        return String.format(Locale.ROOT, """
                {
                    int va_born = texelFetch(u_SectionTimeInfo, int((u_RegionID * 256u) + _draw_id)).r;
                    if (va_born >= 0) {
                        float va_delay = %s;
                        float va_t = clamp(float(u_CurrentTime - va_born) / %d.0 - va_delay, 0.0, 1.0);
                        float va_left = (1.0 - va_t) * (1.0 - va_t) * (1.0 - va_t);
                        float va_h = %d.0;
                        vec3 va_center = position - _vert_position + vec3(8.0);
                        vec2 va_dir = va_center.xz / max(length(va_center.xz), 1.0);
                        %s
                    }
                }
                    """, delay, time, height, move);
    }
}
