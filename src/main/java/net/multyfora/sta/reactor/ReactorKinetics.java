package net.multyfora.sta.reactor;

import static net.multyfora.sta.reactor.MeltdownTuning.*;

import java.util.Arrays;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

public final class ReactorKinetics {

    private static final String KEY_POWER = "Fission";
    private static final String KEY_DOPPLER = "Doppler";
    private static final String KEY_PRECURSORS = "Precursors";
    private static final String KEY_VOID = "Void";
    private static final int GROUPS = DELAYED_FRACTIONS.length;

    public record Inputs(double freePower, double heldPower, double throttle, double excess, double boiling,
            double fuelDoppler) {
    }

    private double power;
    private double doppler;
    private final double[] precursors = new double[GROUPS];
    private double voidFraction;
    private double reactivity;
    private double period = Double.POSITIVE_INFINITY;
    private double growth;
    private double burst;
    private boolean prompt;

    public double step(Inputs in) {
        burst = 0.0D;
        prompt = false;
        double free = in.freePower();
        double target = in.boiling() / (in.boiling() + Math.max(free, ReactorTuning.ROD_POWER));
        voidFraction += (target - voidFraction) * VOID_SMOOTHING;
        double before = power;
        if (in.fuelDoppler() >= 0.0D && free > 0.0D) {
            doppler = in.fuelDoppler();
        }
        reactivity = reactivity(in);
        if (reactivity >= PROMPT_DOLLARS && free > 0.0D) {
            prompt = true;
            double jump = 2.0D * (reactivity - PROMPT_DOLLARS) / POWER_DEFECT_DOLLARS;
            burst = jump * free * dopplerTicks();
            for (int j = 0; j < GROUPS; j++) {
                precursors[j] += DELAYED_LAMBDAS[j] * SECONDS_PER_TICK * DELAYED_FRACTIONS[j] * burst;
            }
            doppler += jump;
            reactivity = reactivity(in);
        }
        int steps = reactivity > PROMPT_SUBSTEP_DOLLARS ? PROMPT_SUBSTEPS : 1;
        double dt = SECONDS_PER_TICK / steps;
        double source = SOURCE_FRACTION * free;
        for (int s = 0; s < steps; s++) {
            double carried = source;
            double held = 0.0D;
            for (int j = 0; j < GROUPS; j++) {
                double ld = DELAYED_LAMBDAS[j] * dt;
                carried += precursors[j] / (1.0D + ld);
                held += ld * DELAYED_FRACTIONS[j] / (1.0D + ld);
            }
            power = carried / Math.max(1.0E-2D, 1.0D - reactivity - held);
            for (int j = 0; j < GROUPS; j++) {
                double ld = DELAYED_LAMBDAS[j] * dt;
                precursors[j] = (precursors[j] + ld * DELAYED_FRACTIONS[j] * power) / (1.0D + ld);
            }
        }
        if (free > 0.0D) {
            doppler += (power / free - doppler) / dopplerTicks();
        } else {
            doppler -= doppler / dopplerTicks();
        }
        if (power < 1.0E-9D) {
            power = 0.0D;
        }
        double rate = before > 1.0E-6D && power > 1.0E-6D ? Math.log(power / before) / SECONDS_PER_TICK : 0.0D;
        growth += (rate - growth) * PERIOD_SMOOTHING;
        period = Math.abs(growth) < 1.0E-4D ? Double.POSITIVE_INFINITY : 1.0D / growth;
        return power;
    }

    private double reactivity(Inputs in) {
        if (in.freePower() <= 0.0D) {
            return -DRY_CORE_DOLLARS;
        }
        double available = in.throttle() * in.heldPower() / in.freePower();
        double feedback = POWER_DEFECT_DOLLARS * (available - doppler);
        if (in.excess() <= 0.0D) {
            feedback = Math.min(RESTRAINED_LIMIT_DOLLARS, feedback);
        }
        double rho = feedback + in.excess() - VOID_DOLLARS * voidFraction;
        if (available < SHIM_ZONE) {
            rho -= SHUTDOWN_MARGIN_DOLLARS * Math.min(1.0D, (SHIM_ZONE - available) / SHIM_ZONE);
        }
        return rho;
    }

    public static double dopplerTicks() {
        return FUEL_RATED_RISE_K / FUEL_HEATUP_K_PER_TICK;
    }

    public static double excess(double multiplication, double heldFraction) {
        double hold = Math.min(1.0D, heldFraction / ROD_HOLD_FRACTION);
        double dollars = UNRESTRAINED_BASE_DOLLARS
                + UNRESTRAINED_DOLLARS_PER_MULTIPLICATION * Math.max(0.0D, multiplication - 1.0D);
        return Math.min(MAX_EXCESS_DOLLARS, dollars) * (1.0D - hold);
    }

    public void prime(double fission) {
        power = Math.max(0.0D, fission);
        for (int j = 0; j < GROUPS; j++) {
            precursors[j] = DELAYED_FRACTIONS[j] * power;
        }
    }

    public double power() {
        return power;
    }

    public double reactivity() {
        return reactivity;
    }

    public double period() {
        return period;
    }

    public double burst() {
        return burst;
    }

    public boolean prompt() {
        return prompt;
    }

    public double voidFraction() {
        return voidFraction;
    }

    public double doppler() {
        return doppler;
    }

    public void reset() {
        power = 0.0D;
        doppler = 0.0D;
        voidFraction = 0.0D;
        reactivity = 0.0D;
        period = Double.POSITIVE_INFINITY;
        growth = 0.0D;
        burst = 0.0D;
        prompt = false;
        Arrays.fill(precursors, 0.0D);
    }

    public void write(CompoundTag tag) {
        if (power <= 0.0D && doppler <= 0.0D) {
            return;
        }
        tag.putDouble(KEY_POWER, power);
        tag.putDouble(KEY_DOPPLER, doppler);
        tag.putDouble(KEY_VOID, voidFraction);
        ListTag list = new ListTag();
        for (double precursor : precursors) {
            list.add(DoubleTag.valueOf(precursor));
        }
        tag.put(KEY_PRECURSORS, list);
    }

    public void read(CompoundTag tag) {
        power = tag.getDouble(KEY_POWER);
        doppler = tag.getDouble(KEY_DOPPLER);
        voidFraction = tag.getDouble(KEY_VOID);
        ListTag list = tag.getList(KEY_PRECURSORS, Tag.TAG_DOUBLE);
        for (int j = 0; j < GROUPS; j++) {
            precursors[j] = j < list.size() ? list.getDouble(j) : DELAYED_FRACTIONS[j] * power;
        }
    }
}
