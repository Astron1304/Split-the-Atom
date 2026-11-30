package net.multyfora.sta.reactor;

import static net.multyfora.sta.reactor.MeltdownTuning.*;

import net.multyfora.sta.burns.SteamBurns;
import net.multyfora.sta.particle.StaParticles;
import net.multyfora.sta.radiation.Fallout;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ReactorAccidents {

    private static boolean breakBlocks = true;
    private static float lastPower;

    private ReactorAccidents() {
    }

    public static void setBreakBlocks(boolean value) {
        breakBlocks = value;
    }

    public static boolean breakBlocks() {
        return breakBlocks;
    }

    public static float lastPower() {
        return lastPower;
    }

    public static void explode(ServerLevel level, Vec3 at, float power, boolean fire) {
        lastPower = power;
        level.explode(null, at.x, at.y, at.z, power, fire,
                breakBlocks ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
    }

    public static float steamExplosion(ServerLevel level, Vec3 at, double kilojoules) {
        return steamExplosion(level, at, kilojoules, 1.0F, 1.0F, false);
    }

    public static float steamExplosion(ServerLevel level, Vec3 at, double kilojoules, float width, float height,
            boolean molten) {
        float power = explosionPower(kilojoules);
        if (power <= 0.0F) {
            return 0.0F;
        }
        explode(level, at, power, false);
        double spread = power * 0.6D;
        level.sendParticles(StaParticles.STEAM.get(), at.x, at.y, at.z, 160, spread, spread, spread, 0.25D);
        MeltdownVisuals.steamBurst(level, at, power, width, height, molten ? 1400.0F : 620.0F, molten);
        SteamBurns.cloud(level, at, power * 1.5D);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 4.0F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 3.0F, 0.5F);
        return power;
    }

    public static void release(ServerLevel level, Vec3 at, double shortLived, double longLived) {
        if (shortLived + longLived <= 0.0D) {
            return;
        }
        double radius = Math.min(RELEASE_MAX_RADIUS, RELEASE_RADIUS + 4.0D * Math.sqrt(shortLived + longLived));
        if (shortLived > 0.0D) {
            Fallout.spill(level, at, shortLived * RELEASE_REFERENCE, radius, RELEASE_SHORT_HALF_LIFE_DAYS);
        }
        if (longLived > 0.0D) {
            Fallout.spill(level, at, longLived * RELEASE_REFERENCE, radius, RELEASE_HALF_LIFE_DAYS);
        }
        level.sendParticles(StaParticles.FALLOUT_DUST.get(), at.x, at.y, at.z, 24, 1.5D, 1.0D, 1.5D, 0.01D);
    }
}
