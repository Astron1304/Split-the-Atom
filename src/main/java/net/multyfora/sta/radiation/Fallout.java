package net.multyfora.sta.radiation;

import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.nuke.NukeScale;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class Fallout {

    private Fallout() {
    }

    public static FalloutPlume depositBurst(ServerLevel level, Vec3 burst, double power, double groundY) {
        if (!RadiationConfig.enabled() || !RadiationConfig.falloutEnabled()) {
            return null;
        }
        burst = SableCompat.toWorld(level, burst);
        double scale = NukeScale.scale(power);
        double height = Math.max(0.0D, burst.y - groundY);
        double ratio = height / (NukeScale.FIREBALL * scale);
        RandomSource random = RandomSource.create(level.getGameTime() ^ Double.doubleToLongBits(burst.x * 31.0D + burst.z));
        FalloutPlume plume = FalloutPlume.burst(burst.x, burst.z, level.getGameTime(), power, ratio, random);
        FalloutSavedData.get(level).add(plume, level.getGameTime());
        return plume;
    }

    public static FalloutPlume spill(ServerLevel level, Vec3 pos, double referenceRate, double radius,
            double halfLifeDays) {
        if (!RadiationConfig.enabled() || !RadiationConfig.falloutEnabled()) {
            return null;
        }
        pos = SableCompat.toWorld(level, pos);
        RandomSource random = RandomSource.create(level.getGameTime() ^ Double.doubleToLongBits(pos.x * 17.0D + pos.z));
        FalloutPlume plume = FalloutPlume.spill(pos.x, pos.z, level.getGameTime(), referenceRate, radius,
                Math.max(halfLifeDays, 1.0D), random);
        FalloutSavedData.get(level).add(plume, level.getGameTime());
        return plume;
    }

    public static double promptRadius(double power) {
        return RadiationConfig.promptRadius() * NukeScale.scale(power);
    }

    public static double promptDoseAt(double power, double distance) {
        double radius = promptRadius(power);
        if (radius <= 0.0D || distance >= radius) {
            return 0.0D;
        }
        double ratio = distance / (0.4D * radius);
        double falloff = 1.0D / (1.0D + ratio * ratio * ratio);
        double edge = 1.0D - Math.pow(distance / radius, 2.0D);
        return RadiationConfig.promptDose() * falloff * Math.max(0.0D, edge);
    }

    public static int prompt(ServerLevel level, Vec3 burst, double power) {
        if (!RadiationConfig.enabled()) {
            return 0;
        }
        burst = SableCompat.toWorld(level, burst);
        double radius = promptRadius(power);
        int hit = 0;
        for (ServerPlayer player : level.players()) {
            if (RadiationProcessor.exempt(player)) {
                continue;
            }
            Vec3 chest = player.position().add(0.0D, player.getBbHeight() * 0.6D, 0.0D);
            double distance = chest.distanceTo(burst);
            if (distance >= radius) {
                continue;
            }
            double depth = Shielding.rayDepth(level, burst, chest);
            double dose = promptDoseAt(power, distance) * Shielding.transmission(depth, RadiationType.GAMMA);
            if (dose > 0.0D) {
                RadiationRegistry.data(player).addAcuteDose(Mth.clamp(dose, 0.0D, 1000.0D));
                hit++;
            }
        }
        if (RadiationConfig.affectMobs()) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(burst, burst).inflate(radius),
                    mob -> !MobRadiationProcessor.exempt(mob))) {
                Vec3 chest = mob.position().add(0.0D, mob.getBbHeight() * 0.6D, 0.0D);
                double distance = chest.distanceTo(burst);
                if (distance >= radius) {
                    continue;
                }
                double depth = Shielding.rayDepth(level, burst, chest);
                double dose = promptDoseAt(power, distance) * Shielding.transmission(depth, RadiationType.GAMMA);
                if (dose > 0.0D) {
                    MobRadiationProcessor.dose(mob, Mth.clamp(dose, 0.0D, 1000.0D));
                    hit++;
                }
            }
        }
        return hit;
    }
}
