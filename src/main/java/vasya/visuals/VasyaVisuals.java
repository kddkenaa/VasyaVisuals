package vasya.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.lwjgl.sdl.SDLScancode;

public class VasyaVisuals implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();

        KeyMapping menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.vasyavisuals.menu", InputConstants.Type.KEYBOARD,
                SDLScancode.SDL_SCANCODE_RSHIFT, KeyMapping.Category.MISC));

        LevelRenderEvents.COLLECT_SUBMITS.register(Shapes::draw);
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register(BlockHighlight::draw);

        // свой прицел вместо ванильного; если выключен, остаётся обычный
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (g, delta) -> {
            if (Crosshair.active()) Crosshair.draw(g);
            else vanilla.extractRenderState(g, delta);
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("vasyavisuals", "hud"), Hud::draw);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                client.gui.setScreen(new MenuScreen());
            }
            Effects.tick(client);
            World.tick(client);
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide()) Effects.hit(entity);
            return InteractionResult.PASS;
        });
    }
}
