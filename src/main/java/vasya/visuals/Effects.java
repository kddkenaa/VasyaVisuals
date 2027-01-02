package vasya.visuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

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
    private static LivingEntity lastVictim;
    private static int lastVictimTick;
    static long killTime;
    static int streak;
    static String victim = "";

    static void tick(Minecraft client) {
        var player = client.player;
        var level = client.level;
        if (player == null || level == null) {
            waves.clear();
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
            if (S.i("3d.jumpMode") != 1) waves.add(new Wave(player.getX(), player.getY() + 0.05, player.getZ()));
            if (S.i("3d.jumpMode") > 0) Shapes.jump(player.getX(), player.getY() + 0.05, player.getZ());
        }
        wasOnGround = onGround;

        // расширяющееся кольцо, живёт 8 тиков
        waves.removeIf(wave -> {
            double radius = 0.4 + wave.age * S.f("jump.speed");
            int life = S.i("jump.life");
            int points = 24 + wave.age * 4;
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2 * i / points;
                spawn(dust((float) i / points, 0.6f - 0.4f * wave.age / life),
                        wave.x + Math.cos(angle) * radius, wave.y, wave.z + Math.sin(angle) * radius,
                        0, 0, 0, 1);
            }
            return ++wave.age >= life;
        });

        if (Config.enabled[Config.ESP] && S.on("esp.particles")) {
            var target = Hud.currentTarget(client);
            if (target != null) {
                // два огонька летают по спирали вокруг цели
                double radius = target.getBbWidth() * 0.8 + 0.15;
                for (int side = 0; side < 2; side++) {
                    for (int i = 0; i < 4; i++) {
                        double phase = ticks * S.f("esp.speed") + i * 0.07;
                        double angle = phase + side * Math.PI;
                        double height = (Math.sin(phase * 0.6 + side * Math.PI) + 1) / 2 * target.getBbHeight();
                        attached(client, target, dust(side * 0.5f, S.f("esp.size") * (0.7f + i * 0.16f)),
                                Math.cos(angle) * radius, height, Math.sin(angle) * radius);
                    }
                }
            }
        }

        // шляпу видно только от третьего лица, чтобы не закрывала обзор
        if (Config.enabled[Config.HAT] && S.i("3d.hatMode") != 1 && !client.options.getCameraType().isFirstPerson()
                && !player.isInvisible()) {
            for (int ring = 0; ring < 4; ring++) {
                double radius = S.f("hat.radius") * (1 - ring * 0.28);
                int points = 24 - ring * 6;
                for (int i = 0; i < points; i++) {
                    double angle = Math.PI * 2 * i / points;
                    attached(client, player, dust((float) i / points, 0.35f),
                            Math.cos(angle) * radius, player.getBbHeight() + S.f("hat.y") + ring * 0.09,
                            Math.sin(angle) * radius);
                }
            }
        }

        if (Config.enabled[Config.AMBIENT] && ticks % 3 == 0) {
            var random = level.getRandom();
            double range = S.f("amb.radius") * 2;
            for (int i = 0; i < S.i("amb.count"); i++) {
                spawn(switch (S.i("amb.type")) {
                            case 1 -> ParticleTypes.SNOWFLAKE;
                            case 2 -> ParticleTypes.CHERRY_LEAVES;
                            case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
                            default -> ParticleTypes.END_ROD;
                        },
                        player.getX() + (random.nextDouble() - 0.5) * range,
                        player.getY() + random.nextDouble() * 6,
                        player.getZ() + (random.nextDouble() - 0.5) * range,
                        0, 0.01, 0, 1);
            }
        }

        var motion = player.getDeltaMovement();
        if (Config.enabled[Config.TRAIL] && S.i("3d.trailMode") != 1 && Math.hypot(motion.x, motion.z) > 0.08) {
            double wide = S.f("trail.radius");
            for (int side = -1; side <= 1; side += 2) {
                double angle = ticks * 0.5 * side;
                spawn(dust(ticks * 0.03f, S.f("trail.size")),
                        player.getX() + Math.cos(angle) * wide,
                        player.getY() + 0.15 + Math.sin(angle) * 0.1,
                        player.getZ() + Math.sin(angle) * wide,
                        0, 0, 0, 1);
            }
        }
    }

    /**
     * Частицы создаются прямо в движке, поэтому настройка "Частицы: минимум"
     * их не отключает (level.addParticle эту настройку учитывает).
     */
    private static void spawn(ParticleOptions options, double x, double y, double z,
                              double vx, double vy, double vz, float scale) {
        var particle = Minecraft.getInstance().particleEngine.createParticle(options, x, y, z, vx, vy, vz);
        if (particle != null && scale != 1) particle.scale(scale);
    }

    /** Живёт два тика и летит вместе с хозяином, чтобы не отставать на бегу. */
    private static void attached(Minecraft client, Entity owner, DustParticleOptions options,
                                 double dx, double dy, double dz) {
        var particle = client.particleEngine.createParticle(options,
                owner.getX() + dx, owner.getY() + dy, owner.getZ() + dz, 0, 0, 0);
        if (particle == null) return;
        particle.setLifetime(2);
        particle.setParticleSpeed(owner.getX() - owner.xo, owner.getY() - owner.yo, owner.getZ() - owner.zo);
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
        Extra.kill(x, y, z);
        if (S.on("kill.beam")) Shapes.kill(x, y, z);
        int style = S.on("kill.particles") ? S.i("kill.style") : -1;
        double radius = S.f("kill.radius");
        float amount = S.f("kill.amount"), size = S.f("kill.size");

        if (style == 0 || style == 5) {
            int n = (int) (40 * amount);
            for (int i = 0; i < n; i++) {
                double angle = i * 0.5;
                spawn(killParticle(i / (float) n), x + Math.cos(angle) * radius * 0.35, y + i * 2.8 / n,
                        z + Math.sin(angle) * radius * 0.35, 0, 0.05, 0, size);
            }
        }
        if (style == 1 || style == 5) {
            int n = (int) (60 * amount);
            for (int i = 0; i < n; i++) {
                double h = 1 - 2 * (i + 0.5) / n, r = Math.sqrt(1 - h * h), angle = i * 2.39996;
                double dx = Math.cos(angle) * r, dz = Math.sin(angle) * r;
                spawn(killParticle(i / (float) n), x, y + 1, z,
                        dx * radius * 0.2, h * radius * 0.2, dz * radius * 0.2, size);
            }
        }
        if (style == 2 || style == 5) {
            int n = (int) (32 * amount);
            for (int ring = 0; ring < 3; ring++) {
                for (int i = 0; i < n; i++) {
                    double angle = Math.PI * 2 * i / n, r = radius * (1 - ring * 0.25);
                    spawn(killParticle(i / (float) n), x + Math.cos(angle) * r, y + 0.1 + ring * 0.6,
                            z + Math.sin(angle) * r, 0, 0, 0, size);
                }
            }
        }
        if (style == 3 || style == 5) {
            int n = (int) (48 * amount);
            for (int i = 0; i < n; i++) {
                double angle = i * 0.35, r = radius * (1 - i / (double) n);
                for (int side = -1; side <= 1; side += 2) {
                    spawn(killParticle(i / (float) n), x + side * Math.cos(angle) * r, y + i * 3.0 / n,
                            z + side * Math.sin(angle) * r, 0, 0.01, 0, size);
                }
            }
        }
        if (style == 4 || style == 5) {
            int n = (int) (36 * amount);
            for (int i = 0; i < n; i++) {
                double angle = i * 2.39996, out = radius * 0.08 * (0.3 + (i % 5) / 5.0);
                spawn(killParticle(i / (float) n), x, y + 0.5, z,
                        Math.cos(angle) * out, 0.25 + (i % 7) * 0.02, Math.sin(angle) * out, size);
            }
        }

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

    private static ParticleOptions killParticle(float offset) {
        return switch (S.i("kill.particle")) {
            case 1 -> ParticleTypes.TOTEM_OF_UNDYING;
            case 2 -> ParticleTypes.FLAME;
            case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 4 -> ParticleTypes.HEART;
            case 5 -> dust(offset, 1.2f);
            default -> ParticleTypes.END_ROD;
        };
    }

    static void hit(Entity entity) {
        if (entity instanceof LivingEntity living && S.allowed("kill", living)) {
            lastVictim = living;
            lastVictimTick = ticks;
        }
        if (S.allowed("mark", entity)) Hud.lastHit = System.currentTimeMillis();
        if (!S.allowed("hit", entity)) return;
        Extra.hit(entity);
        var level = Minecraft.getInstance().level;
        if (level == null || !Config.enabled[Config.BURST]) return;
        var random = level.getRandom();
        double cx = entity.getX(), cy = entity.getY() + entity.getBbHeight() / 2, cz = entity.getZ();
        Shapes.hit(cx, cy, cz);
        // сфера из цветной пыли и разлетающиеся искры
        int count = S.i("hit.count");
        double radius = S.f("hit.radius");
        for (int i = 0; i < count; i++) {
            double y = 1 - 2 * (i + 0.5) / count;
            double r = Math.sqrt(1 - y * y);
            double angle = i * 2.39996;
            spawn(dust(i / (float) count, S.f("hit.size")), cx + Math.cos(angle) * r * radius,
                    cy + y * radius, cz + Math.sin(angle) * r * radius, 0, 0, 0, 1);
        }
        for (int i = 0; i < S.i("hit.sparks"); i++) {
            spawn(ParticleTypes.END_ROD, cx, cy, cz, (random.nextDouble() - 0.5) * 0.3,
                    random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.3, 1);
        }
    }

    private static DustParticleOptions dust(float offset, float scale) {
        return new DustParticleOptions(Config.color(offset), scale);
    }
}
