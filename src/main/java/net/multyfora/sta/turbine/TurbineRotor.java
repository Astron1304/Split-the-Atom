package net.multyfora.sta.turbine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

public final class TurbineRotor {

    private static final String KEY_RPM = "Rpm";
    private static final String KEY_POWER = "Power";

    private double rpm;
    private double powerKw;

    public void tick(TurbineSize size, double shaftKw) {
        double smoothing = 1.0D / TurbineTuning.POWER_SMOOTHING_TICKS;
        powerKw += (Math.max(0.0D, shaftKw) - powerKw) * smoothing;
        if (powerKw < 1.0E-3D) {
            powerKw = 0.0D;
        }

        double target = targetRpm(size, powerKw);
        double rated = size.ratedRpm();
        if (rpm < target) {
            rpm = Math.min(target, rpm + rated / (TurbineTuning.SPOOL_UP_SECONDS * 20.0D));
        } else if (rpm > target) {
            rpm = Math.max(target, rpm - rated / (TurbineTuning.COAST_DOWN_SECONDS * 20.0D));
        }
    }

    public static double targetRpm(TurbineSize size, double kilowatts) {
        double load = kilowatts / size.ratedKw();
        if (load < TurbineTuning.MIN_POWER_FRACTION) {
            return 0.0D;
        }
        return size.ratedRpm() * Mth.clamp(Math.sqrt(load), TurbineTuning.MIN_RUN_FRACTION, 1.0D);
    }

    public float networkRpm() {
        int steps = (int) Math.floor(rpm / TurbineTuning.SPEED_STEP);
        return steps * TurbineTuning.SPEED_STEP;
    }

    public double rpm() {
        return rpm;
    }

    public double powerKw() {
        return powerKw;
    }

    public double stressUnits() {
        return powerKw * TurbineTuning.SU_PER_KW;
    }

    public void stop() {
        rpm = 0.0D;
        powerKw = 0.0D;
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble(KEY_RPM, rpm);
        tag.putDouble(KEY_POWER, powerKw);
        return tag;
    }

    public void read(CompoundTag tag) {
        rpm = Math.max(0.0D, tag.getDouble(KEY_RPM));
        powerKw = Math.max(0.0D, tag.getDouble(KEY_POWER));
    }
}
