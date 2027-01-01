package vasya.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.lwjgl.sdl.SDLScancode;

public class VasyaVisuals implements ClientModInitializer {
    private boolean wasOnGround = true;

    @Override
    public void onInitializeClient() {
        Config.load();

        KeyMapping menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.vasyavisuals.menu", InputConstants.Type.KEYBOARD,
                SDLScancode.SDL_SCANCODE_RSHIFT, KeyMapping.Category.MISC));

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("vasyavisuals", "hud"), Hud::draw);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                client.gui.setScreen(new MenuScreen());
            }
            jumpCircle(client);
        });

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (Config.hitParticles && level.isClientSide()) {
                var dust = dust();
                var random = level.getRandom();
                for (int i = 0; i < 20; i++) {
                    level.addParticle(dust,
                            entity.getX() + random.nextDouble() - 0.5,
                            entity.getY() + random.nextDouble() * entity.getBbHeight(),
                            entity.getZ() + random.nextDouble() - 0.5,
                            0, 0, 0);
                }
            }
            return InteractionResult.PASS;
        });
    }

    private void jumpCircle(Minecraft client) {
        var player = client.player;
        var level = client.level;
        if (player == null || level == null) {
            wasOnGround = true;
            return;
        }
        boolean onGround = player.onGround();
        if (Config.jumpCircle && wasOnGround && !onGround && player.getDeltaMovement().y > 0) {
            var dust = dust();
            for (int i = 0; i < 40; i++) {
                double angle = Math.PI * 2 * i / 40;
                level.addParticle(dust,
                        player.getX() + Math.cos(angle) * 0.9,
                        player.getY() + 0.05,
                        player.getZ() + Math.sin(angle) * 0.9,
                        0, 0, 0);
            }
        }
        wasOnGround = onGround;
    }

    private static DustParticleOptions dust() {
        return new DustParticleOptions(Config.COLORS[Config.color], 1.0f);
    }
}
