package vasya.visuals;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

final class MenuScreen extends Screen {
    MenuScreen() {
        super(Component.literal("VasyaVisuals"));
    }

    @Override
    protected void init() {
        toggle(0, "HUD", () -> Config.hud, () -> Config.hud = !Config.hud);
        toggle(1, "Панель цели", () -> Config.target, () -> Config.target = !Config.target);
        toggle(2, "Круг при прыжке", () -> Config.jumpCircle, () -> Config.jumpCircle = !Config.jumpCircle);
        toggle(3, "Частицы удара", () -> Config.hitParticles, () -> Config.hitParticles = !Config.hitParticles);
        addRenderableWidget(Button.builder(colorLabel(), button -> {
            Config.color = (Config.color + 1) % Config.COLORS.length;
            Config.save();
            button.setMessage(colorLabel());
        }).bounds(width / 2 - 100, row(4), 200, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Готово"), button -> onClose())
                .bounds(width / 2 - 100, row(5) + 8, 200, 20).build());
    }

    private int row(int index) {
        return height / 2 - 75 + index * 24;
    }

    private void toggle(int index, String name, BooleanSupplier value, Runnable flip) {
        addRenderableWidget(Button.builder(label(name, value.getAsBoolean()), button -> {
            flip.run();
            Config.save();
            button.setMessage(label(name, value.getAsBoolean()));
        }).bounds(width / 2 - 100, row(index), 200, 20).build());
    }

    private static Component label(String name, boolean on) {
        return Component.literal(name + ": " + (on ? "вкл" : "выкл"));
    }

    private static Component colorLabel() {
        return Component.literal("Цвет: " + Config.COLOR_NAMES[Config.color]);
    }
}
