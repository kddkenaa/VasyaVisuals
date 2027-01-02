package vasya.visuals;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Клиентская часть: отправляет мою косметику и запоминает чужую. */
final class Sync {
    static final Map<UUID, Map<String, Float>> OTHERS = new HashMap<>();
    private static String sent = "";
    private static int ticks;

    static void setup() {
        ClientPlayNetworking.registerGlobalReceiver(Net.Looks.TYPE,
                (payload, context) -> OTHERS.put(payload.player(), parse(payload.data())));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> sent = "");
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            OTHERS.clear();
            sent = "";
        });
    }

    private static Map<String, Float> parse(String data) {
        Map<String, Float> values = new HashMap<>();
        for (String pair : data.split(";")) {
            int eq = pair.indexOf('=');
            if (eq < 0) continue;
            String key = pair.substring(0, eq);
            // принимаем только настройки косметики, остальное чужой игрок менять не может
            if (!Cosmetics.SHARED.contains(key)) continue;
            try {
                float value = Float.parseFloat(pair.substring(eq + 1));
                if (Float.isFinite(value)) values.put(key, value);
            } catch (NumberFormatException ignored) {
                // мусорное значение пропускаем
            }
        }
        return values;
    }

    static void tick(Minecraft client) {
        if (client.player == null || ++ticks % 20 != 0 || !ClientPlayNetworking.canSend(Net.Looks.TYPE)) return;
        var data = new StringBuilder();
        for (String key : Cosmetics.SHARED) {
            float value = S.f(key);
            // цвет "из темы" передаём готовым, иначе другие увидят свой
            int dot = key.indexOf('.');
            String prefix = key.substring(0, dot);
            if (key.endsWith(".mode") && value == 0) value = 2;
            else if (S.ALL.containsKey(prefix + ".mode") && S.i(prefix + ".mode") == 0) {
                int rgb = S.rgb(prefix, 0);
                if (key.endsWith(".r")) value = rgb >> 16 & 255;
                if (key.endsWith(".g")) value = rgb >> 8 & 255;
                if (key.endsWith(".b")) value = rgb & 255;
            }
            data.append(key).append('=').append(value).append(';');
        }
        String now = data.toString();
        if (now.equals(sent) || now.length() > Net.MAX) return;
        sent = now;
        ClientPlayNetworking.send(new Net.Looks(client.player.getUUID(), now));
    }
}
