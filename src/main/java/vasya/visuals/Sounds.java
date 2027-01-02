package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Мягкий звук при критическом ударе. */
final class Sounds {
    static void setup() {
        S.module(2, "Звук крита", "Нежный дзынь", -1, "crit.on");
        S.group("Основное", true);
        S.flag("crit.on", "Звук крита", true);
        S.pick("crit.sound", "Звук", 0, "хрусталь", "колокольчик", "искорка");
        S.num("crit.volume", "Громкость", 0.6f, 0.1f, 1, 0.1f);
        S.num("crit.pitch", "Высота тона", 1.2f, 0.5f, 2, 0.1f);
        S.button("▶ Послушать", Sounds::play);
    }

    static void attack(Entity target) {
        var player = Minecraft.getInstance().player;
        if (player == null || !S.on("crit.on") || !(target instanceof LivingEntity)) return;
        // те же условия, что и у крита в игре; решает сервер, так что изредка звук может ошибиться
        boolean crit = player.getAttackStrengthScale(0.5f) > 0.9f && player.fallDistance > 0
                && !player.onGround() && !player.onClimbable() && !player.isInWater()
                && !player.isPassenger() && !player.isSprinting();
        if (crit) play();
    }

    private static void play() {
        SoundEvent sound = switch (S.i("crit.sound")) {
            case 1 -> SoundEvents.NOTE_BLOCK_CHIME.value();
            case 2 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            default -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(sound, S.f("crit.pitch"), S.f("crit.volume")));
    }
}
