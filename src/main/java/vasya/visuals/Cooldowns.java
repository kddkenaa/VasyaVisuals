package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Панель отката: всё, что у тебя сейчас на кд, с иконкой, временем и неоновой полоской. */
final class Cooldowns {
    private static final int WIDTH = 140, HEADER = 16, ROW = 24;

    private static final class Entry {
        final ItemStack icon;
        float part = 1, anchorPart;
        long anchorTime, done;
        /** Доля отката в миллисекунду; 0, пока не измерили. */
        float rate;

        Entry(ItemStack icon) { this.icon = icon; }
    }

    private record Row(ItemStack icon, String time, float part, boolean ready) {}

    private static final Map<Object, Entry> entries = new LinkedHashMap<>();
    private static Object owner;

    static void draw(GuiGraphicsExtractor g, Minecraft client, float partial) {
        var player = client.player;
        // после смерти или перезахода старые записи не нужны
        if (owner != player) {
            entries.clear();
            owner = player;
        }
        var cooldowns = player.getCooldowns();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty() || cooldowns.getCooldownPercent(stack, partial) <= 0) continue;
            // предметы с общим откатом идут одной строкой
            Object group = cooldowns.getCooldownGroup(stack);
            Entry old = entries.get(group);
            if (old == null || old.done != 0) entries.put(group, new Entry(stack.copy()));
        }

        long now = System.currentTimeMillis();
        List<Row> rows = new ArrayList<>();
        var it = entries.values().iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            // копия остаётся, даже если последний предмет потрачен
            float part = cooldowns.getCooldownPercent(e.icon, partial);
            if (part <= 0) {
                if (e.done == 0) e.done = now;
                if (!S.on("cil.done") || now - e.done > 900) it.remove();
                else rows.add(new Row(e.icon, "готово", 1, true));
                continue;
            }
            // игра не говорит длину отката, поэтому меряем, как быстро он убывает
            if (part > e.part + 0.05f) {
                e.anchorTime = 0;
                e.rate = 0;
            }
            if (part < e.part) {
                if (e.anchorTime == 0) {
                    e.anchorTime = now;
                    e.anchorPart = part;
                } else if (now - e.anchorTime >= 250 && e.anchorPart > part) {
                    e.rate = (e.anchorPart - part) / (now - e.anchorTime);
                }
            }
            e.part = part;
            rows.add(new Row(e.icon, e.rate > 0 ? time(part / e.rate / 1000) : "...", part, false));
        }

        // пример, чтобы панель было видно при настройке
        if (rows.isEmpty() && (Hud.editing || client.gui.screen() instanceof MenuScreen)) {
            rows.add(new Row(new ItemStack(Items.ENDER_PEARL), "12с", 0.75f, false));
            rows.add(new Row(new ItemStack(Items.CHORUS_FRUIT), "0.8с", 0.2f, false));
        }
        if (rows.isEmpty()) return;

        int h = HEADER + rows.size() * ROW + 3;
        int[] b = Hud.at(g, Config.COOLITEMS, WIDTH, h);
        int x = b[0], y = b[1];
        Draw.panel(g, x, y, WIDTH, h);
        int accent = Config.color(0);
        g.text(client.font, "Откат", x + 8, y + 5, 0xFFFFFFFF, true);
        String count = String.valueOf(rows.size());
        g.text(client.font, count, x + WIDTH - 8 - client.font.width(count), y + 5, 0xFF000000 | accent, true);
        glowLine(g, x + 8, y + HEADER - 1, WIDTH - 16, accent);

        int line = y + HEADER + 3;
        for (Row row : rows) {
            int color = row.ready() ? 0x7CFFB0 : Config.color(0.15f);
            Draw.round(g, x + 5, line, 20, 20, 0x50000000);
            g.item(row.icon(), x + 7, line + 2);
            int timeWidth = client.font.width(row.time());
            String name = client.font.plainSubstrByWidth(row.icon().getHoverName().getString(), WIDTH - 44 - timeWidth);
            g.text(client.font, name, x + 30, line + 3, 0xFFE8E8F0, true);
            g.text(client.font, row.time(), x + WIDTH - 8 - timeWidth, line + 3, 0xFF000000 | (row.ready() ? color : 0xFFFFFF), true);

            int full = WIDTH - 38, fill = Math.max(1, Math.round(full * Math.min(1, row.part())));
            g.fill(x + 30, line + 15, x + 30 + full, line + 17, 0x30FFFFFF);
            glowLine(g, x + 30, line + 15, fill, color);
            line += ROW;
        }
        g.pose().popMatrix();
    }

    /** Неоновая черта: белое ядро и цветной ореол. */
    private static void glowLine(GuiGraphicsExtractor g, int x, int y, int w, int color) {
        g.fill(x - 1, y - 2, x + w + 1, y + 4, 0x18000000 | color);
        g.fill(x, y - 1, x + w, y + 3, 0x40000000 | color);
        g.fill(x, y, x + w, y + 2, 0xFF000000 | color);
        g.fill(x, y, x + w, y + 1, 0x90FFFFFF);
    }

    private static String time(float seconds) {
        if (seconds < 10) return String.format(Locale.ROOT, "%.1fс", seconds);
        int whole = (int) Math.ceil(seconds);
        return whole < 60 ? whole + "с" : String.format(Locale.ROOT, "%d:%02d", whole / 60, whole % 60);
    }
}
