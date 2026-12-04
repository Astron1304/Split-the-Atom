package net.multyfora.sta.reactor;

import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.particle.BurstGlowOptions;
import net.multyfora.sta.particle.BurstParticleOptions;
import net.multyfora.sta.particle.ReactorSmokeOptions;
import net.multyfora.sta.particle.StaParticles;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class MeltdownVisuals {

    public static final double VIEW_DISTANCE = 512.0D;

    private MeltdownVisuals() {
    }

    public static void send(ServerLevel level, ParticleOptions options, double x, double y, double z, int count,
            double dx, double dy, double dz, double speed) {
        double reach = VIEW_DISTANCE * VIEW_DISTANCE;
        Vec3 world = SableCompat.toWorld(level, new Vec3(x, y, z));
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(world) <= reach) {
                level.sendParticles(player, options, true, world.x, world.y, world.z, count, dx, dy, dz, speed);
            }
        }
    }

    public static void smoke(ServerLevel level, Vec3 at, float scale, float glow, int count, double spread) {
        send(level, new ReactorSmokeOptions(scale, glow, 1.0F), at.x, at.y, at.z, count, spread, spread * 0.4D,
                spread, 0.02D);
    }

    public static void embers(ServerLevel level, Vec3 at, int count, double spread, double speed) {
        send(level, StaParticles.EMBER.get(), at.x, at.y, at.z, count, spread, spread * 0.5D, spread, speed);
    }

    public static void steamBurst(ServerLevel level, Vec3 at, float power, float width, float height,
            float temperature, boolean molten) {
        float radius = Mth.clamp(1.5F + power * 0.9F, 1.5F, 14.0F);
        float span = Math.max(width, 1.0F);
        float tall = Math.max(height, 1.0F);
        double base = at.y - tall / 2.0D;
        send(level, new BurstParticleOptions(radius, span, tall, temperature, 0.9F, 0.35F), at.x, base + 0.5D,
                at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        send(level, new BurstGlowOptions(radius, tall, span, temperature, 0.9F), at.x, at.y, at.z, 1, 0.0D, 0.0D,
                0.0D, 0.0D);
        double spread = radius * 0.5D;
        smoke(level, at, 1.2F + radius * 0.25F, molten ? 0.8F : 0.0F, 10 + (int) (radius * 3.0F), spread);
        if (molten) {
            embers(level, at, 40 + (int) (power * 12.0F), spread * 0.4D, 0.5D + power * 0.04D);
        }
    }

    public static void fireball(ServerLevel level, Vec3 at, float power, boolean detonation) {
        RandomSource random = level.random;
        double reach = Mth.clamp(power * 0.6D, 1.0D, 10.0D);
        send(level, ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        int flames = 40 + (int) (power * (detonation ? 30.0F : 15.0F));
        for (int i = 0; i < flames; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6D + 0.25D, random.nextGaussian())
                    .normalize();
            double speed = (detonation ? 0.45D : 0.22D) * reach * (0.4D + random.nextDouble() * 0.6D);
            send(level, ParticleTypes.FLAME, at.x, at.y, at.z, 0, dir.x, dir.y, dir.z, speed);
        }
        send(level, ParticleTypes.EXPLOSION, at.x, at.y, at.z, 3 + (int) power, reach * 0.4D, reach * 0.3D,
                reach * 0.4D, 0.0D);
        smoke(level, at, 1.0F + (float) reach * 0.3F, 0.9F, 8 + (int) (reach * 2.0D), reach * 0.5D);
        embers(level, at, 20 + (int) (power * 6.0F), reach * 0.3D, 0.35D);
    }
}
