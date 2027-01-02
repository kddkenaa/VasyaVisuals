package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.Supplier;

/** Свой звук критического удара вместо обычного. */
final class Sounds {
    private record Choice(String name, Supplier<SoundEvent> sound) {}

    private static final Choice[] CHOICES = {
            new Choice("колокольчик", () -> SoundEvents.NOTE_BLOCK_CHIME.value()),
            new Choice("звоночек", () -> SoundEvents.NOTE_BLOCK_BELL.value()),
            new Choice("арфа", () -> SoundEvents.NOTE_BLOCK_HARP.value()),
            new Choice("флейта", () -> SoundEvents.NOTE_BLOCK_FLUTE.value()),
            new Choice("плинк", () -> SoundEvents.NOTE_BLOCK_PLING.value()),
            new Choice("ксилофон", () -> SoundEvents.NOTE_BLOCK_XYLOPHONE.value()),
            new Choice("металлофон", () -> SoundEvents.NOTE_BLOCK_IRON_XYLOPHONE.value()),
            new Choice("8 бит", () -> SoundEvents.NOTE_BLOCK_BIT.value()),
            new Choice("хрусталь", () -> SoundEvents.AMETHYST_BLOCK_CHIME),
            new Choice("кристалл", () -> SoundEvents.AMETHYST_CLUSTER_BREAK),
            new Choice("стекло", () -> SoundEvents.GLASS_BREAK),
            new Choice("искорка", () -> SoundEvents.EXPERIENCE_ORB_PICKUP),
            new Choice("попадание", () -> SoundEvents.ARROW_HIT_PLAYER),
            new Choice("салют", () -> SoundEvents.FIREWORK_ROCKET_TWINKLE),
            new Choice("чары", () -> SoundEvents.ENCHANTMENT_TABLE_USE),
            new Choice("колокол", () -> SoundEvents.BELL_BLOCK),
            new Choice("уровень", () -> SoundEvents.PLAYER_LEVELUP),
            new Choice("наковальня", () -> SoundEvents.ANVIL_LAND)};

    static void setup() {
        String[] names = new String[CHOICES.length];
        for (int i = 0; i < names.length; i++) names[i] = CHOICES[i].name();
        S.module(2, "Звук крита", "Свой вместо обычного", -1, "crit.on");
        S.group("Основное", true);
        S.flag("crit.on", "Звук крита", true);
        S.flag("crit.mute", "Убрать обычный звук", true);
        // новые ключи, чтобы старый выбор не указывал на другой звук
        S.pick("crit.kind", "Звук (нажимай < >)", 0, names);
        S.num("crit.volume", "Громкость", 1, 0.1f, 1, 0.1f);
        S.num("crit.layers", "Усиление", 2, 1, 5, 1);
        S.num("crit.pitch", "Высота тона", 1.2f, 0.5f, 2, 0.1f);
        S.button("▶ Послушать", Sounds::play);
    }

    private static long lastCrit;

    static boolean justCrit() {
        return System.currentTimeMillis() - lastCrit < 1000;
    }

    static void attack(Entity target) {
        var player = Minecraft.getInstance().player;
        if (player == null || !S.on("crit.on") || !(target instanceof LivingEntity)) return;
        // те же условия, что и у крита в игре; решает сервер, так что изредка звук может ошибиться
        boolean crit = player.getAttackStrengthScale(0.5f) > 0.9f && player.fallDistance > 0
                && !player.onGround() && !player.onClimbable() && !player.isInWater()
                && !player.isPassenger() && !player.isSprinting();
        if (crit) {
            lastCrit = System.currentTimeMillis();
            play();
        }
    }

    /** Удар по манекену не уходит на сервер, поэтому обычные звуки боя играем сами. */
    static void fake(Entity target) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        float charge = player.getAttackStrengthScale(0.5f);
        if (System.currentTimeMillis() - lastCrit < 50) {
            if (!S.on("crit.mute")) local(SoundEvents.PLAYER_ATTACK_CRIT);
        } else if (charge > 0.9f) {
            local(player.isSprinting() ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : SoundEvents.PLAYER_ATTACK_STRONG);
        } else {
            local(SoundEvents.PLAYER_ATTACK_WEAK);
        }
        local(SoundEvents.PLAYER_HURT);
    }

    private static void local(SoundEvent sound) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1f, 1f));
    }

    private static void play() {
        SoundEvent sound = CHOICES[S.i("crit.kind")].sound().get();
        // одинаковые звуки разом складываются и звучат громче
        for (int i = 0; i < S.i("crit.layers"); i++) {
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(sound, S.f("crit.pitch"), S.f("crit.volume")));
        }
    }
}
