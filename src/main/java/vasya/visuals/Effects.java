package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;


final class Effects {
    private static boolean wasOnGround = true;
    private static int ticks;
    private static LivingEntity lastVictim;
    private static int lastVictimTick;
    static long killTime;
    static int streak;
    static String victim = "";

    static void tick(Minecraft client) {
        var player = client.player;
        var level = client.level;
        if (player == null || level == null) {
            lastVictim = null;
            wasOnGround = true;
            return;
        }
        if (client.isPaused()) return;
        ticks++;

        // убийство засчитывается, если ударенный умер в течение 3 секунд
        if (lastVictim != null) {
            if (lastVictim.isDeadOrDying()) {
                if (Config.enabled[Config.KILL]) kill(lastVictim);
                lastVictim = null;
            } else if (ticks - lastVictimTick > 60) {
                lastVictim = null;
            }
        }

        boolean onGround = player.onGround();
        if (Config.enabled[Config.JUMP] && wasOnGround && !onGround && player.getDeltaMovement().y > 0) {
            Neon.jump(player.getX(), player.getY(), player.getZ());
        }
        wasOnGround = onGround;
    }

    static void kill(Entity entity) {
        long now = System.currentTimeMillis();
        streak = now - killTime < 10000 ? streak + 1 : 1;
        killTime = now;
        victim = entity.getName().getString();
        burstKill(entity.getX(), entity.getY(), entity.getZ());
    }

    /** Кнопка "проверить" в меню: эффект в трёх блоках перед игроком. */
    static void test() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var look = player.getLookAngle();
        double flat = Math.max(0.01, Math.hypot(look.x, look.z));
        burstKill(player.getX() + look.x / flat * 3, player.getY(), player.getZ() + look.z / flat * 3);
        streak = 1;
        victim = "проверка";
        killTime = System.currentTimeMillis();
    }

    private static void burstKill(double x, double y, double z) {
        Neon.kill(x, y, z);
        SoundEvent sound = switch (S.i("kill.sound")) {
            case 1 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case 2 -> SoundEvents.PLAYER_LEVELUP;
            case 3 -> SoundEvents.BELL_BLOCK;
            default -> null;
        };
        if (sound != null) {
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(sound, 1f, S.f("kill.volume")));
        }
    }

    static void hit(Entity entity) {
        if (entity instanceof LivingEntity living && !Fake.is(entity) && S.allowed("kill", living)) {
            lastVictim = living;
            lastVictimTick = ticks;
        }
        if (S.allowed("mark", entity)) Hud.lastHit = System.currentTimeMillis();
        if (Config.enabled[Config.BURST] && S.allowed("hit", entity)) {
            Neon.hit(entity.getX(), entity.getY() + entity.getBbHeight() * 0.6, entity.getZ());
        }
    }
}
