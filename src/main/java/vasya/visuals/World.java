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
        // новая анимация чанков включается после перезагрузки шейдеров
        if (client.gui.screen() == null && ChunkAnim.needsReload()) client.reloadResourcePacks();
        if (client.level == null || !Config.enabled[Config.TIME]) return;
        int weather = S.i("time.weather");
        if (weather == 0) return;
        client.level.setRainLevel(weather >= 2 ? 1 : 0);
        client.level.setThunderLevel(weather == 3 ? 1 : 0);
    }

    public static boolean skyActive() { return Config.enabled[Config.SKY]; }

    public static boolean fogActive() { return skyActive(); }

    public static int skyColor() { return S.i("sky.style") > 0 ? Sky.color() : S.rgb("sky", 0); }

    public static int fogColor() { return Extra.horizon(); }
}
