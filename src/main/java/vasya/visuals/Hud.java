package vasya.visuals;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

import java.util.Locale;

final class Hud {
    private static final int BACKGROUND = 0x90000000;

    static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null) return;
        int color = 0xFF000000 | Config.COLORS[Config.color];

        if (Config.hud) {
            var info = client.getConnection() == null ? null : client.getConnection().getPlayerInfo(player.getUUID());
            int ping = info == null ? 0 : info.getLatency();
            String top = "VasyaVisuals | FPS " + client.getFps() + " | " + ping + " ms";
            String xyz = String.format(Locale.ROOT, "XYZ %.1f %.1f %.1f", player.getX(), player.getY(), player.getZ());
            int width = Math.max(client.font.width(top), client.font.width(xyz)) + 10;
            graphics.fill(4, 4, 4 + width, 30, BACKGROUND);
            graphics.fill(4, 4, 6, 30, color);
            graphics.text(client.font, top, 10, 8, color, true);
            graphics.text(client.font, xyz, 10, 19, 0xFFFFFFFF, true);
        }

        if (Config.target && client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity target && !target.isInvisible()) {
            String name = target.getName().getString();
            String health = String.format(Locale.ROOT, "HP %.1f / %.1f", target.getHealth(), target.getMaxHealth());
            int width = Math.max(100, Math.max(client.font.width(name), client.font.width(health)) + 10);
            int x = graphics.guiWidth() / 2 + 15;
            int y = graphics.guiHeight() / 2 + 10;
            float part = Math.clamp(target.getHealth() / target.getMaxHealth(), 0f, 1f);
            graphics.fill(x, y, x + width, y + 32, BACKGROUND);
            graphics.text(client.font, name, x + 5, y + 4, 0xFFFFFFFF, true);
            graphics.text(client.font, health, x + 5, y + 15, 0xFFFFFFFF, true);
            graphics.fill(x + 5, y + 26, x + 5 + (int) ((width - 10) * part), y + 29, color);
        }
    }
}
