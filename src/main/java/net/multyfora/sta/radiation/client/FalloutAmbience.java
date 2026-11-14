package net.multyfora.sta.radiation.client;

import net.multyfora.sta.StaClientConfig;
import net.multyfora.sta.particle.StaParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

public final class FalloutAmbience {

    private static final double DUST_FLOOR = 2.0E-5D;
    private static final double DUST_DECADES = 5.0D;
    private static final double ASH_FLOOR = 1.0E-3D;
    private static final double ASH_DECADES = 3.0D;
    private static final double WIND = 0.012D;

    private static double groundRate;
    private static double settling;

    private FalloutAmbience() {
    }

    public static double groundRate() {
        return groundRate;
    }

    public static void tick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null || mc.isPaused() || !ClientRadiation.hasFallout()) {
            groundRate = 0.0D;
            settling = 0.0D;
            return;
        }
        long now = level.getGameTime();
        double x = player.getX();
        double z = player.getZ();
        if (now % 10L == 0L || groundRate <= 0.0D) {
            groundRate = ClientRadiation.groundRate(x, z, now);
            settling = ClientRadiation.settling(x, z, now);
        }
        float density = StaClientConfig.radiationParticles().density();
        if (density <= 0.0F) {
            return;
        }
        double angle = ClientRadiation.windAngle(x, z);
        double windX = Math.cos(angle) * WIND;
        double windZ = Math.sin(angle) * WIND;
        RandomSource random = level.random;

        if (groundRate > DUST_FLOOR) {
            double strength = Mth.clamp(Math.log10(groundRate / DUST_FLOOR) / DUST_DECADES, 0.0D, 1.0D);
            int count = roll(random, density * (0.25D + 2.4D * strength));
            for (int i = 0; i < count; i++) {
                double r = 1.5D + random.nextDouble() * 12.0D;
                double a = random.nextDouble() * Mth.TWO_PI;
                double px = x + Math.cos(a) * r;
                double pz = z + Math.sin(a) * r;
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(px), Mth.floor(pz));
                if (Math.abs(surface - player.getY()) > 10.0D) {
                    continue;
                }
                double py = surface + 0.1D + random.nextDouble() * random.nextDouble() * 3.0D;
                level.addParticle(StaParticles.FALLOUT_DUST.get(), px, py, pz, windX, 0.0D, windZ);
            }
        }

        if (settling > ASH_FLOOR) {
            double strength = Mth.clamp(Math.log10(settling / ASH_FLOOR) / ASH_DECADES, 0.0D, 1.0D);
            int count = roll(random, density * (1.0D + 8.0D * strength));
            for (int i = 0; i < count; i++) {
                double r = Math.sqrt(random.nextDouble()) * 16.0D;
                double a = random.nextDouble() * Mth.TWO_PI;
                double px = x + Math.cos(a) * r - windX * 200.0D;
                double pz = z + Math.sin(a) * r - windZ * 200.0D;
                double py = player.getY() + 8.0D + random.nextDouble() * 12.0D;
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(px), Mth.floor(pz));
                if (py < surface) {
                    continue;
                }
                level.addParticle(StaParticles.FALLOUT_ASH.get(), px, py, pz, windX * 1.5D, 0.0D, windZ * 1.5D);
            }
        }
    }

    private static int roll(RandomSource random, double expected) {
        int whole = (int) expected;
        return whole + (random.nextDouble() < expected - whole ? 1 : 0);
    }
}
