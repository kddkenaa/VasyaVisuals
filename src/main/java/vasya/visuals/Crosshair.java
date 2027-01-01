package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class Crosshair {
    static boolean active() {
        var client = Minecraft.getInstance();
        return Config.enabled[Config.CROSSHAIR] && client.player != null
                && client.options.getCameraType().isFirstPerson();
    }

    static void draw(GuiGraphicsExtractor g) {
        Extra.crosshair(g);
    }
}
