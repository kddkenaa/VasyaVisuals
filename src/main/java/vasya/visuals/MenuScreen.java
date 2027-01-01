package vasya.visuals;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class MenuScreen extends Screen {
    MenuScreen() {
        super(Component.literal("VasyaVisuals"));
    }

    @Override
    protected void init() {
        for (int i = 0; i < Config.NAMES.length; i++) {
            int index = i;
            addRenderableWidget(Button.builder(label(index), button -> {
                Config.enabled[index] = !Config.enabled[index];
                Config.save();
                button.setMessage(label(index));
            }).bounds(width / 2 - 152 + (i % 2) * 154, top() + (i / 2) * 24, 150, 20).build());
        }
        addRenderableWidget(Button.builder(themeLabel(), button -> {
            Config.theme = (Config.theme + 1) % Config.THEME_NAMES.length;
            Config.save();
            button.setMessage(themeLabel());
        }).bounds(width / 2 - 152, top() + 144, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Готово"), button -> onClose())
                .bounds(width / 2 + 2, top() + 144, 150, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        Draw.panel(graphics, width / 2 - 162, top() - 28, 324, 202);
        graphics.centeredText(font, "VasyaVisuals", width / 2, top() - 17, 0xFF000000 | Config.color(0));
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private int top() {
        return height / 2 - 74;
    }

    private static Component label(int index) {
        return Component.literal(Config.NAMES[index] + (Config.enabled[index] ? "  §a●" : "  §8○"));
    }

    private static Component themeLabel() {
        return Component.literal("Тема: " + Config.THEME_NAMES[Config.theme]);
    }
}
