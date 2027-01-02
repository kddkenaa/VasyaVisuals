package vasya.visuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** Положение, размер и анимации рук от первого лица. */
public final class ViewModel {
    private static final String[] KEYS = {"x", "y", "z", "rx", "ry", "rz", "size", "width", "swing", "power", "sharp", "equip"};
    private static String preview = "";

    // x, y, z, rx, ry, rz, size, width, swing, power, sharp, equip
    // пресеты держат предмет в кадре: "отдаление" только положительное, высота почти не опускается
    private static final float[][] PRESETS = {
            {0, 0, 0, 0, 0, 0, 1, 1, 0, 1, 1, 1},
            {0.06f, 0.02f, 0.08f, 0, 0, 0, 0.7f, 1, 0, 1, 1, 1},
            {0.1f, -0.06f, 0.1f, 0, 0, 0, 0.8f, 1, 5, 0.7f, 1.4f, 0},
            {-0.08f, 0.04f, 0.06f, -14, -8, 6, 0.9f, 1, 2, 1, 1.5f, 0},
            {0.08f, 0.04f, 0.2f, 4, 12, -8, 1.1f, 1, 4, 1, 0.8f, 1},
            {0.04f, 0.04f, 0.1f, -6, 10, 18, 0.9f, 0.85f, 3, 1, 1.2f, 0}};

    static void preset(String p, int n) {
        for (int i = 0; i < KEYS.length; i++) S.set(p + KEYS[i], PRESETS[n][i]);
    }

    static boolean matches(String p, int n) {
        for (int i = 0; i < KEYS.length; i++) {
            if (Math.abs(S.f(p + KEYS[i]) - PRESETS[n][i]) > 0.005f) return false;
        }
        return true;
    }

    static void copy(String from, String to) {
        for (String key : KEYS) S.set(to + key, S.f(from + key));
        S.set(to + "on", S.f(from + "on"));
    }

    static void saveMine(String p) {
        var data = new StringBuilder();
        for (String key : KEYS) data.append(S.f(p + key)).append(';');
        Config.myPreset = data.toString();
    }

    static void loadMine(String p) {
        String[] data = Config.myPreset.split(";");
        if (data.length != KEYS.length) return;
        try {
            for (int i = 0; i < KEYS.length; i++) S.set(p + KEYS[i], Float.parseFloat(data[i]));
        } catch (NumberFormatException e) {
            System.err.println("VasyaVisuals: пресет повреждён: " + e);
        }
    }

    static void togglePreview(String p) {
        preview = preview.equals(p) ? "" : p;
    }

    static void stopPreview() {
        preview = "";
    }

    private static String prefix(boolean main) {
        // правая вкладка = основная рука, левая = вторая
        return main ? "r." : "l.";
    }

    public static boolean active(boolean main) {
        return S.on(prefix(main) + "on");
    }

    public static boolean skipShield(boolean main) {
        return S.on(prefix(main) + "noshield");
    }

    /** Обычный звук крита рядом с собой глушится, когда включён свой. */
    public static boolean muteSound(net.minecraft.sounds.SoundEvent sound, double x, double y, double z) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        return player != null && sound == net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_CRIT
                && S.on("crit.on") && S.on("crit.mute") && Sounds.justCrit() && player.distanceToSqr(x, y, z) < 2.25;
    }

    public static boolean hideArmor(net.minecraft.world.entity.LivingEntity entity,
                                    net.minecraft.world.entity.EquipmentSlot slot) {
        if (entity != net.minecraft.client.Minecraft.getInstance().player || !S.on("hide.on")) return false;
        return switch (slot) {
            case HEAD -> S.on("hide.head");
            case CHEST -> S.on("hide.chest");
            case LEGS -> S.on("hide.legs");
            case FEET -> S.on("hide.feet");
            default -> false;
        };
    }

    public static boolean hideFire() {
        return S.on("fire.hide");
    }

    public static boolean smallShield() {
        return S.on("shield.on");
    }

    /** Уменьшает щит поверх настроек руки. */
    public static void shield(PoseStack pose, int side) {
        float px = side * 0.56f, py = -0.52f, pz = -0.72f, size = S.f("shield.size");
        pose.translate(px, py + S.f("shield.lift"), pz);
        pose.scale(size, size, size);
        pose.translate(-px, -py, -pz);
    }

    public static boolean emptyHand(boolean main) {
        return S.on(prefix(main) + "empty");
    }

    /** Фаза удара, которую получит ванильная анимация. */
    public static float vanillaSwing(boolean main, float swing) {
        String p = prefix(main);
        if (preview.equals(p)) swing = (System.currentTimeMillis() % 800) / 800f;
        return S.i(p + "swing") == 0 ? swing : 0;
    }

    public static float equip(boolean main, float equip) {
        return S.on(prefix(main) + "equip") ? equip : 0;
    }

    /** side: 1 для правой стороны экрана, -1 для левой. */
    public static void apply(PoseStack pose, boolean main, int side, float swing) {
        String p = prefix(main);
        if (preview.equals(p)) swing = (System.currentTimeMillis() % 800) / 800f;

        // крутим и масштабируем вокруг места, где рука держит предмет
        float px = side * 0.56f, py = -0.52f, pz = -0.72f;
        pose.translate(px + side * S.f(p + "x"), py + S.f(p + "y"), pz - S.f(p + "z"));
        pose.rotateDegrees(Axis.XP, S.f(p + "rx"));
        pose.rotateDegrees(Axis.YP, side * S.f(p + "ry"));
        pose.rotateDegrees(Axis.ZP, side * S.f(p + "rz"));
        swing(pose, S.i(p + "swing"), side, swing, S.f(p + "power"), S.f(p + "sharp"));
        float size = S.f(p + "size");
        pose.scale(size * S.f(p + "width"), size, size);
        pose.translate(-px, -py, -pz);
    }

    private static void swing(PoseStack pose, int style, int side, float t, float power, float sharp) {
        if (style == 0 || style == 6 || t <= 0 || t >= 1) return;
        float phase = (float) Math.pow(t, 1 / sharp);
        float wave = (float) Math.sin(phase * Math.PI) * power;
        switch (style) {
            case 1 -> {
                pose.translate(0, 0.12f * wave, -0.1f * wave);
                pose.rotateDegrees(Axis.XP, -80 * wave);
            }
            case 2 -> {
                pose.translate(-side * 0.15f * wave, 0.05f * wave, -0.55f * wave);
                pose.rotateDegrees(Axis.XP, -25 * wave);
            }
            case 3 -> pose.rotateDegrees(Axis.XP, -360 * phase);
            case 4 -> {
                pose.translate(-side * 0.4f * wave, 0, -0.15f * wave);
                pose.rotateDegrees(Axis.YP, side * 60 * wave);
                pose.rotateDegrees(Axis.ZP, side * 50 * wave);
                pose.rotateDegrees(Axis.XP, -40 * wave);
            }
            case 5 -> {
                float soft = (float) Math.sin(Math.sqrt(phase) * Math.PI) * power;
                pose.rotateDegrees(Axis.ZP, -side * 35 * soft);
                pose.rotateDegrees(Axis.XP, -45 * soft);
            }
            default -> { }
        }
    }
}
