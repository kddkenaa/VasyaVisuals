package vasya.visuals;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.UUID;

/** Манекен для проверки визуалов: живёт только в твоём клиенте, сервер о нём не знает. */
final class Fake {
    private static final int ID = -732001;
    private static RemotePlayer body;
    private static Object world;

    static void setup() {
        S.module(2, "Фейк игрок", "Манекен для проверки", -1, "fake.on");
        S.group("Управление", true);
        S.flag("fake.on", "Показывать", false);
        S.button("Переставить ко мне", Fake::remove);
        S.button("Надеть на него мои вещи", Fake::dress);
    }

    static boolean is(Entity entity) {
        return body != null && entity == body;
    }

    static RemotePlayer body() {
        return body;
    }

    static void tick(Minecraft client) {
        if (client.level != world) {
            // в новом мире манекен не появляется сам
            world = client.level;
            body = null;
            S.set("fake.on", 0);
        }
        if (client.level == null || client.player == null) return;
        if (!S.on("fake.on")) remove();
        else if (body == null) spawn(client);
    }

    private static void spawn(Minecraft client) {
        var me = client.player;
        var look = me.getLookAngle();
        double flat = Math.max(0.01, Math.hypot(look.x, look.z));
        body = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "[Fake]"));
        body.setId(ID);
        float yaw = me.getYRot() + 180;
        body.snapTo(me.getX() + look.x / flat * 3, me.getY(), me.getZ() + look.z / flat * 3, yaw, 0);
        body.setYHeadRot(yaw);
        body.setYBodyRot(yaw);
        dress();
        client.level.addEntity(body);
    }

    private static void dress() {
        var me = Minecraft.getInstance().player;
        if (body == null || me == null) return;
        for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            body.setItemSlot(slot, me.getItemBySlot(slot).copy());
        }
    }

    private static void remove() {
        var level = Minecraft.getInstance().level;
        if (body != null && level != null) level.removeEntity(ID, Entity.RemovalReason.DISCARDED);
        body = null;
    }

    /** Удар по манекену: краснеет и играет звук, но здоровье не убывает. */
    static void attacked() {
        if (body == null) return;
        body.hurtDuration = 10;
        body.hurtTime = 10;
        body.setHealth(body.getMaxHealth());
        resetCooldown();
    }

    /**
     * Удар по манекену отменяется до того, как игра сбросит перезарядку, и выходит как в 1.8.
     * Сбрасываем сами. По имени, чтобы мод не падал, если в игре его переименуют.
     */
    private static void resetCooldown() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        for (Class<?> type = player.getClass(); type != null; type = type.getSuperclass()) {
            try {
                var method = type.getDeclaredMethod("resetAttackStrengthTicker");
                method.setAccessible(true);
                method.invoke(player);
                return;
            } catch (NoSuchMethodException ignored) {
                // ищем выше по иерархии
            } catch (ReflectiveOperationException e) {
                System.err.println("VasyaVisuals: перезарядка не сброшена: " + e);
                return;
            }
        }
        for (Class<?> type = player.getClass(); type != null; type = type.getSuperclass()) {
            try {
                var field = type.getDeclaredField("attackStrengthTicker");
                field.setAccessible(true);
                field.setInt(player, 0);
                return;
            } catch (NoSuchFieldException ignored) {
                // ищем выше по иерархии
            } catch (ReflectiveOperationException e) {
                System.err.println("VasyaVisuals: перезарядка не сброшена: " + e);
                return;
            }
        }
        System.err.println("VasyaVisuals: не нашёл перезарядку атаки в этой версии игры");
    }
}
