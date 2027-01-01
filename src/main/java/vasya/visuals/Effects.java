package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

final class Effects {
    private static final class Wave {
        final double x, y, z;
        int age;

        Wave(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private static final List<Wave> waves = new ArrayList<>();
    private static boolean wasOnGround = true;
    private static int ticks;

    static void tick(Minecraft client) {
        var player = client.player;
        var level = client.level;
        if (player == null || level == null) {
            waves.clear();
            wasOnGround = true;
            return;
        }
        if (client.isPaused()) return;
        ticks++;

        boolean onGround = player.onGround();
        if (Config.enabled[Config.JUMP] && wasOnGround && !onGround && player.getDeltaMovement().y > 0) {
            waves.add(new Wave(player.getX(), player.getY() + 0.05, player.getZ()));
        }
        wasOnGround = onGround;

        // расширяющееся кольцо, живёт 8 тиков
        waves.removeIf(wave -> {
            double radius = 0.4 + wave.age * 0.22;
            int points = 24 + wave.age * 4;
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2 * i / points;
                level.addParticle(dust((float) i / points, 0.6f - wave.age * 0.05f),
                        wave.x + Math.cos(angle) * radius, wave.y, wave.z + Math.sin(angle) * radius,
                        0, 0, 0);
            }
            return ++wave.age >= 8;
        });

        if (Config.enabled[Config.ESP]) {
            var target = Hud.currentTarget(client);
            if (target != null) {
                // два огонька летают по спирали вокруг цели
                double radius = target.getBbWidth() * 0.8 + 0.15;
                for (int side = 0; side < 2; side++) {
                    for (int i = 0; i < 4; i++) {
                        double phase = ticks * 0.25 + i * 0.07;
                        double angle = phase + side * Math.PI;
                        double height = (Math.sin(phase * 0.6 + side * Math.PI) + 1) / 2 * target.getBbHeight();
                        level.addParticle(dust(side * 0.5f, 0.35f + i * 0.08f),
                                target.getX() + Math.cos(angle) * radius, target.getY() + height,
                                target.getZ() + Math.sin(angle) * radius, 0, 0, 0);
                    }
                }
            }
        }

        // шляпу видно только от третьего лица, чтобы не закрывала обзор
        if (Config.enabled[Config.HAT] && !client.options.getCameraType().isFirstPerson()
                && !player.isInvisible() && ticks % 2 == 0) {
            for (int ring = 0; ring < 4; ring++) {
                double radius = 0.65 - ring * 0.18;
                int points = 24 - ring * 6;
                for (int i = 0; i < points; i++) {
                    double angle = Math.PI * 2 * i / points;
                    level.addParticle(dust((float) i / points, 0.35f),
                            player.getX() + Math.cos(angle) * radius,
                            player.getY() + player.getBbHeight() + 0.05 + ring * 0.09,
                            player.getZ() + Math.sin(angle) * radius, 0, 0, 0);
                }
            }
        }

        if (Config.enabled[Config.AMBIENT] && ticks % 3 == 0) {
            var random = level.getRandom();
            level.addParticle(ParticleTypes.END_ROD,
                    player.getX() + (random.nextDouble() - 0.5) * 16,
                    player.getY() + random.nextDouble() * 6,
                    player.getZ() + (random.nextDouble() - 0.5) * 16,
                    0, 0.01, 0);
        }

        var motion = player.getDeltaMovement();
        if (Config.enabled[Config.TRAIL] && Math.hypot(motion.x, motion.z) > 0.08) {
            for (int side = -1; side <= 1; side += 2) {
                double angle = ticks * 0.5 * side;
                level.addParticle(dust(ticks * 0.03f, 0.7f),
                        player.getX() + Math.cos(angle) * 0.35,
                        player.getY() + 0.15 + Math.sin(angle) * 0.1,
                        player.getZ() + Math.sin(angle) * 0.35,
                        0, 0, 0);
            }
        }
    }

    static void hit(Entity entity) {
        Hud.lastHit = System.currentTimeMillis();
        var level = Minecraft.getInstance().level;
        if (level == null || !Config.enabled[Config.BURST]) return;
        var random = level.getRandom();
        double cx = entity.getX(), cy = entity.getY() + entity.getBbHeight() / 2, cz = entity.getZ();
        // сфера из цветной пыли и разлетающиеся искры
        for (int i = 0; i < 20; i++) {
            double y = 1 - 2 * (i + 0.5) / 20;
            double r = Math.sqrt(1 - y * y);
            double angle = i * 2.39996;
            level.addParticle(dust(i / 20f, 0.6f),
                    cx + Math.cos(angle) * r * 0.8, cy + y * 0.8, cz + Math.sin(angle) * r * 0.8,
                    0, 0, 0);
        }
        for (int i = 0; i < 4; i++) {
            level.addParticle(ParticleTypes.END_ROD, cx, cy, cz,
                    (random.nextDouble() - 0.5) * 0.3, random.nextDouble() * 0.2,
                    (random.nextDouble() - 0.5) * 0.3);
        }
    }

    private static DustParticleOptions dust(float offset, float scale) {
        return new DustParticleOptions(Config.color(offset), scale);
    }
}
