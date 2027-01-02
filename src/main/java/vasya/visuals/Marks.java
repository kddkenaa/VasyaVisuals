package vasya.visuals;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Метки: хранение, сообщения в чат, показ в мире и на компасе. */
final class Marks {
    record Mark(String name, int x, int y, int z, String dim, String world) {}

    private static final int[] COLORS = {0x7FE7FF, 0xFFB3D1, 0xB9FF9A, 0xFFD37F, 0xC9B3FF};
    static final List<Mark> ALL = new ArrayList<>();
    private static S.Group list;
    private static boolean dirty = true;
    private static boolean wasDead;

    static void setup() {
        S.module(6, "Метки", "Точки в мире", -1, "marks.on");
        S.group("Вид", true);
        S.flag("marks.on", "Показывать метки", true);
        S.flag("marks.screen", "Значок в мире", true);
        S.flag("marks.compass", "Точки на компасе", true);
        S.num("marks.size", "Размер значка", 3, 2, 8, 1);
        S.num("marks.alpha", "Яркость", 170, 40, 255, 5);
        S.group("Мои метки", true);
        list = S.group;

        S.module(6, "Место смерти", "Координаты в чат", -1, "death.msg");
        S.group("Основное", true);
        S.flag("death.msg", "Писать координаты", true);
        S.flag("death.auto", "Сразу ставить метку", false);
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("vasyavisuals-marks.txt");
    }

    static void load() {
        if (!Files.exists(file())) return;
        try {
            for (String line : Files.readAllLines(file(), StandardCharsets.UTF_8)) {
                String[] p = line.split("\t");
                if (p.length != 6) continue;
                ALL.add(new Mark(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                        Integer.parseInt(p[3]), p[4], p[5]));
            }
        } catch (IOException | NumberFormatException e) {
            System.err.println("VasyaVisuals: не удалось прочитать метки: " + e);
        }
        dirty = true;
    }

    private static void save() {
        var lines = new ArrayList<String>();
        for (Mark m : ALL) {
            lines.add(m.name() + "\t" + m.x() + "\t" + m.y() + "\t" + m.z() + "\t" + m.dim() + "\t" + m.world());
        }
        try {
            Files.write(file(), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("VasyaVisuals: не удалось сохранить метки: " + e);
        }
    }

    /** Сервер или одиночный мир, чтобы метки не смешивались. */
    private static String world() {
        var client = Minecraft.getInstance();
        if (client.getCurrentServer() != null) return client.getCurrentServer().ip;
        var server = client.getSingleplayerServer();
        return server == null ? "?" : server.getWorldData().getLevelName();
    }

    private static String dimension() {
        return Minecraft.getInstance().level.dimension().identifier().toString();
    }

    static void add(String name, int x, int y, int z, String dim) {
        ALL.add(new Mark(name, x, y, z, dim, world()));
        dirty = true;
        save();
    }

    static void tick(Minecraft client) {
        // список в меню пересобирается здесь, а не во время клика по нему
        if (dirty) rebuild();
        var player = client.player;
        if (player == null || client.level == null) {
            wasDead = false;
            return;
        }
        boolean dead = player.isDeadOrDying();
        if (dead && !wasDead) died(player.getBlockX(), player.getBlockY(), player.getBlockZ());
        wasDead = dead;
    }

    private static void died(int x, int y, int z) {
        String dim = dimension();
        if (S.on("death.auto")) add("Смерть " + (ALL.size() + 1), x, y, z, dim);
        if (!S.on("death.msg")) return;
        String xyz = x + " " + y + " " + z;
        var copy = Component.literal("[" + xyz + "]").withStyle(style -> style.withColor(0x7FE7FF)
                .withClickEvent(new ClickEvent.CopyToClipboard(xyz))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Нажми, чтобы скопировать"))));
        var mark = Component.literal("[Поставить метку]").withStyle(style -> style.withColor(0xB9FF9A)
                .withClickEvent(new ClickEvent.RunCommand("/vmark " + xyz + " " + dim)));
        Minecraft.getInstance().player.sendSystemMessage(
                Component.literal("Ты умер: ").append(copy).append(" ").append(mark));
    }

    private static void rebuild() {
        dirty = false;
        list.opts.clear();
        S.group = list;
        S.button("Поставить метку здесь", () -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return;
            add("Метка " + (ALL.size() + 1), player.getBlockX(), player.getBlockY(), player.getBlockZ(), dimension());
        });
        for (Mark m : ALL) {
            // слева копирование координат, справа удаление
            S.button(m.name(), () -> Minecraft.getInstance().keyboardHandler
                    .setClipboard(m.x() + " " + m.y() + " " + m.z())).half = true;
            S.button("удалить", () -> {
                ALL.remove(m);
                dirty = true;
                save();
            }).half = true;
        }
    }

    private static boolean here(Mark m) {
        return m.world().equals(world()) && m.dim().equals(dimension());
    }

    static void hud(GuiGraphicsExtractor g, float partial) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || !S.on("marks.on") || !S.on("marks.screen")) return;
        if (!client.options.getCameraType().isFirstPerson()) return;

        Vec3 eye = player.getEyePosition(partial);
        double yaw = Math.toRadians(player.getViewYRot(partial)), pitch = Math.toRadians(player.getViewXRot(partial));
        Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward);
        double focus = g.guiHeight() / 2.0 / Math.tan(Math.toRadians(client.options.fov().get()) / 2);
        int alpha = S.i("marks.alpha") << 24, size = S.i("marks.size");

        for (int n = 0; n < ALL.size(); n++) {
            Mark m = ALL.get(n);
            if (!here(m)) continue;
            Vec3 d = new Vec3(m.x() + 0.5, m.y() + 1, m.z() + 0.5).subtract(eye);
            double depth = d.dot(forward);
            if (depth < 0.1) continue;
            int x = (int) (g.guiWidth() / 2.0 + d.dot(right) / depth * focus);
            int y = (int) (g.guiHeight() / 2.0 - d.dot(up) / depth * focus);
            if (x < 0 || y < 0 || x > g.guiWidth() || y > g.guiHeight()) continue;
            int color = alpha | COLORS[n % COLORS.length];
            // ромбик из горизонтальных полосок
            for (int row = -size; row <= size; row++) {
                int half = size - Math.abs(row);
                g.fill(x - half, y + row, x + half + 1, y + row + 1, color);
            }
            // подпись только когда смотришь на метку, чтобы не мешала
            if (Math.abs(x - g.guiWidth() / 2) < 30 && Math.abs(y - g.guiHeight() / 2) < 30) {
                String text = String.format(Locale.ROOT, "%s  %.0f м", m.name(), d.length());
                g.centeredText(client.font, text, x, y + size + 4, 0xFFFFFFFF);
            }
        }
    }

    /** Точки меток поверх компаса; cx — его середина. */
    static void compass(GuiGraphicsExtractor g, int cx, int y, int reach) {
        var player = Minecraft.getInstance().player;
        if (!S.on("marks.on") || !S.on("marks.compass")) return;
        for (int n = 0; n < ALL.size(); n++) {
            Mark m = ALL.get(n);
            if (!here(m)) continue;
            double bearing = Math.toDegrees(Math.atan2(-(m.x() + 0.5 - player.getX()), m.z() + 0.5 - player.getZ()));
            double diff = ((bearing - player.getYRot()) % 360 + 540) % 360 - 180;
            if (Math.abs(diff) > reach) continue;
            g.fill(cx + (int) diff - 1, y, cx + (int) diff + 2, y + 3, 0xFF000000 | COLORS[n % COLORS.length]);
        }
    }
}
