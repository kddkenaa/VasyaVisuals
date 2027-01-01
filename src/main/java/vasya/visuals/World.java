package vasya.visuals;

import net.minecraft.client.Minecraft;

/** Время, погода, небо и туман: меняется только картинка у игрока. */
public final class World {
    public static boolean timeActive() {
        return Config.enabled[Config.TIME] && Minecraft.getInstance().level != null;
    }

    /** 0 тиков в игре это 6 утра. */
    public static long timeTicks() {
        return Math.floorMod(S.i("time.hour") - 6, 24) * 1000L;
    }

    static void tick(Minecraft client) {
        if (client.level == null || !Config.enabled[Config.TIME]) return;
        int weather = S.i("time.weather");
        if (weather == 0) return;
        client.level.setRainLevel(weather >= 2 ? 1 : 0);
        client.level.setThunderLevel(weather == 3 ? 1 : 0);
    }

    public static boolean skyActive() { return Config.enabled[Config.SKY]; }

    public static boolean fogActive() { return Config.enabled[Config.FOG]; }

    public static int skyColor() { return S.rgb("sky", 0); }

    public static int fogColor() { return S.rgb("fog", 0.2f); }

    public static float fogStart() { return S.f("fog.start"); }

    public static float fogEnd() { return Math.max(S.f("fog.end"), S.f("fog.start") + 8); }
}
