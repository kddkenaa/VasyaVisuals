package vasya.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.network.chat.Component;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.lwjgl.sdl.SDLScancode;

public class VasyaVisuals implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // настройки меню создаются сразу: без файла настроек (первый запуск) игра падала на метках
        S.ALL.size();
        Config.load();
        Marks.load();
        Sync.setup();

        // команда нужна для кнопки "Поставить метку" в чате
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> dispatcher.register(
                ClientCommands.literal("vmark")
                        .then(ClientCommands.argument("x", IntegerArgumentType.integer())
                        .then(ClientCommands.argument("y", IntegerArgumentType.integer())
                        .then(ClientCommands.argument("z", IntegerArgumentType.integer())
                        .then(ClientCommands.argument("dim", StringArgumentType.greedyString())
                        .executes(context -> {
                            Marks.add("Метка " + (Marks.ALL.size() + 1),
                                    IntegerArgumentType.getInteger(context, "x"),
                                    IntegerArgumentType.getInteger(context, "y"),
                                    IntegerArgumentType.getInteger(context, "z"),
                                    StringArgumentType.getString(context, "dim"));
                            context.getSource().sendFeedback(Component.literal("Метка поставлена"));
                            return 1;
                        })))))));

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
            Marks.tick(client);
            Cosmetics.tick(client);
            Fake.tick(client);
            Sync.tick(client);
        });

        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                level.isClientSide() && Fake.is(entity) ? InteractionResult.FAIL : InteractionResult.PASS);

        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide()) {
                Sounds.attack(entity);
                Effects.hit(entity);
                if (Fake.is(entity)) {
                    Sounds.fake(entity);
                    Fake.attacked();
                    // FAIL: удар по манекену не уходит на сервер
                    return InteractionResult.FAIL;
                }
            }
            return InteractionResult.PASS;
        });
    }
}
