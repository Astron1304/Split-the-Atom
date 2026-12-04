package net.multyfora.sta.radiation.client;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.radiation.FalloutPlume;
import net.multyfora.sta.radiation.FalloutSyncPayload;
import net.multyfora.sta.radiation.MedicalReportPayload;
import net.multyfora.sta.radiation.RadiationEventPayload;
import net.multyfora.sta.radiation.RadiationStatusPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

public final class ClientRadiation {

    private static RadiationStatusPayload status = RadiationStatusPayload.CLEAR;
    private static long statusTick = Long.MIN_VALUE;
    private static final List<FalloutPlume> PLUMES = new ArrayList<>();
    private static double intensity;
    private static double hourTicks = 1000.0D;

    private ClientRadiation() {
    }

    public static void handleStatus(RadiationStatusPayload payload) {
        status = payload;
        Minecraft mc = Minecraft.getInstance();
        statusTick = mc.level == null ? 0L : mc.level.getGameTime();
    }

    public static void handleEvent(RadiationEventPayload payload) {
        SicknessEffects.onEvent(payload.event());
    }

    public static void handleFallout(FalloutSyncPayload payload) {
        PLUMES.clear();
        for (CompoundTag tag : payload.plumes()) {
            PLUMES.add(FalloutPlume.load(tag));
        }
        intensity = payload.intensity();
        hourTicks = Math.max(1.0D, payload.hourTicks());
    }

    public static void handleReport(MedicalReportPayload payload) {
        Minecraft.getInstance().setScreen(new MedicalReportScreen(payload.report()));
    }

    public static void reset() {
        status = RadiationStatusPayload.CLEAR;
        statusTick = Long.MIN_VALUE;
        PLUMES.clear();
    }

    public static RadiationStatusPayload status() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.getGameTime() - statusTick > 200L || mc.level.getGameTime() < statusTick) {
            return RadiationStatusPayload.CLEAR;
        }
        return status;
    }

    public static boolean ill() {
        RadiationStatusPayload s = status();
        return !s.exempt() && (s.nausea() > 0.01F || s.fatigue() > 0.01F || s.fever() > 0.01F
                || s.vascular() > 0.01F || s.failure() > 0.01F || s.collapseTicks() > 0);
    }

    public static boolean hasFallout() {
        return !PLUMES.isEmpty() && intensity > 0.0D;
    }

    public static double groundRate(double x, double z, long gameTime) {
        double sum = 0.0D;
        for (FalloutPlume plume : PLUMES) {
            sum += plume.rateAt(x, z, gameTime, intensity, hourTicks);
        }
        return sum;
    }

    public static double settling(double x, double z, long gameTime) {
        double best = 0.0D;
        for (FalloutPlume plume : PLUMES) {
            double settle = plume.settling(x, z, gameTime, hourTicks);
            if (settle > 0.0D) {
                double rate = plume.peakRateAt(x, z, intensity);
                best = Math.max(best, settle * rate);
            }
        }
        return best;
    }

    public static double windAngle(double x, double z) {
        FalloutPlume nearest = null;
        double best = Double.MAX_VALUE;
        for (FalloutPlume plume : PLUMES) {
            double dx = x - plume.x();
            double dz = z - plume.z();
            double distance = dx * dx + dz * dz;
            if (distance < best) {
                best = distance;
                nearest = plume;
            }
        }
        return nearest == null ? 0.0D : nearest.windAngle();
    }
}
