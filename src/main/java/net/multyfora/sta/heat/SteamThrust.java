package net.multyfora.sta.heat;

import net.multyfora.sta.compat.sable.SableCompat;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

public final class SteamThrust {

    private SteamThrust() {
    }

    public static double force(double pressure, double area) {
        return HeatTuning.STEAM_THRUST_COEFFICIENT * Math.max(0.0D, pressure - HeatTuning.AMBIENT_PRESSURE)
                * Math.max(0.0D, area);
    }

    public static void jet(ServerLevel level, double x, double y, double z, Direction face, double pressure,
            double area) {
        double force = force(pressure, area);
        if (force <= 0.0D) {
            return;
        }
        Vec3 back = new Vec3(-face.getStepX(), -face.getStepY(), -face.getStepZ()).scale(force);
        SableCompat.thrust(level, new Vec3(x, y, z), back, HeatTuning.STEAM_THRUST_HOLD);
    }
}
