package net.multyfora.sta.fuel;

import static net.multyfora.sta.reactor.MeltdownTuning.*;

import java.util.Arrays;

import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.reactor.ReactorTuning;

import net.minecraft.nbt.CompoundTag;

public final class RodThermal {

    private static final String KEY_FUEL = "FuelK";
    private static final String KEY_CLAD = "CladK";
    private static final String KEY_OXIDATION = "Oxidation";
    private static final String KEY_DECAY = "Decay";
    private static final double OPERATING_SHARE = 0.3D;
    private static final String KEY_FILM = "Film";
    private static final String KEY_BREACHED = "Breached";
    private static final String KEY_STAMP = "ThermalStamp";
    private static final double OXIDATION_HEAT = OXIDATION_HEAT_SECONDS * 20.0D * ReactorTuning.ROD_POWER;
    private static final double[] DECAY_KEEP = new double[DECAY_SECONDS.length];
    private static final double[] DECAY_BUILD_KEEP = new double[DECAY_SECONDS.length];

    static {
        for (int k = 0; k < DECAY_SECONDS.length; k++) {
            DECAY_KEEP[k] = Math.exp(-SECONDS_PER_TICK / DECAY_SECONDS[k]);
            DECAY_BUILD_KEEP[k] = Math.exp(-SECONDS_PER_TICK * DECAY_BUILDUP_SPEEDUP / DECAY_SECONDS[k]);
        }
    }

    public record Step(double toCoolant, double hydrogen, boolean breached, boolean melted, boolean absorberMelt) {
    }

    public record Conditions(double sinkK, double drySinkK, boolean water, boolean saturated, boolean forced) {
    }

    private double fuelK = HeatTuning.AMBIENT_TEMPERATURE;
    private double cladK = HeatTuning.AMBIENT_TEMPERATURE;
    private double oxidation;
    private final double[] decay = new double[DECAY_SECONDS.length];
    private boolean film;
    private boolean breached;
    private double rated = ReactorTuning.ROD_POWER;
    private boolean tended;
    private long stamp = Long.MIN_VALUE;

    public Step tick(double fission, double ratedPower, double cover, Conditions at) {
        tended = true;
        rated = Math.max(1.0D, ratedPower);
        double capacity = rated / FUEL_HEATUP_K_PER_TICK;
        double gap = rated / (FUEL_RATED_RISE_K * GAP_SHARE);

        double rate = bakerJust(cladK) * (at.water() ? 1.0D : STARVED_STEAM) * (breached ? BREACHED_OXIDATION : 1.0D);
        double grown = Math.min(1.0D - oxidation,
                rate * SECONDS_PER_TICK / (2.0D * Math.max(oxidation, OXIDATION_FLOOR)));
        oxidation += grown;

        double generated = (1.0D - decayShare()) * fission + decayHeat() + grown * OXIDATION_HEAT;
        double wet = cover * (film ? FILM_FACTOR : WET_FACTOR) * gap;
        double dry = (1.0D - cover) * gap * DRY_FACTOR * (1.0D + Math.pow(cladK / DRY_RADIATION_K, 3.0D));
        double out = Math.max(1.0E-9D, wet + dry);
        double sink = (wet * at.sinkK() + dry * at.drySinkK()) / out;
        double series = 1.0D / (1.0D / gap + 1.0D / out);
        fuelK = (fuelK + (generated + series * sink) / capacity) / (1.0D + series / capacity);
        double removed = series * (fuelK - sink);
        cladK += (sink + removed / out - cladK) * CLAD_RELAX;

        boolean operating = fission >= OPERATING_SHARE * rated;
        for (int k = 0; k < decay.length; k++) {
            double target = DECAY_FRACTIONS[k] * fission;
            decay[k] = target + (decay[k] - target)
                    * (operating || decay[k] < target ? DECAY_BUILD_KEEP[k] : DECAY_KEEP[k]);
        }

        if (cover <= 0.0D) {
            film = false;
        } else if (!film) {
            double flux = removed * wet / out;
            double chf = (at.saturated() ? CHF_SATURATED : CHF_SUBCOOLED) * (at.forced() ? 1.0D : NATURAL_CHF);
            film = flux > chf * rated * cover;
        } else if (cladK < at.sinkK() + REWET_SUPERHEAT_K) {
            film = false;
        }

        boolean burst = !breached && cladK >= CLAD_BURST_K;
        breached |= burst;
        boolean melted = fuelK >= FUEL_MELT_K || cladK >= CLAD_MELT_K && oxidation < CLAD_MELT_MAX_OXIDATION;
        return new Step(removed, grown * HYDROGEN_PER_ROD, burst, melted, cladK >= ABSORBER_MELT_K);
    }

    public void catchUp(long now) {
        if (stamp != Long.MIN_VALUE && now - stamp > 2L) {
            double seconds = (now - stamp - 1L) * SECONDS_PER_TICK;
            for (int k = 0; k < decay.length; k++) {
                decay[k] *= Math.exp(-seconds / DECAY_SECONDS[k]);
            }
        }
        stamp = now;
    }

    public boolean untended() {
        boolean idle = !tended;
        tended = false;
        return idle;
    }

    public boolean warm() {
        return decayHeat() > 1.0E-4D * rated || fuelK > HeatTuning.AMBIENT_TEMPERATURE + 5.0D;
    }

    public void deposit(double heat) {
        fuelK += heat / (rated / FUEL_HEATUP_K_PER_TICK);
    }

    public boolean breach() {
        boolean fresh = !breached;
        breached = true;
        return fresh;
    }

    public void settle(double kelvin) {
        if (fuelK < kelvin) {
            fuelK = kelvin;
        }
        if (cladK < kelvin) {
            cladK = kelvin;
        }
    }

    public void prime(double fission) {
        for (int k = 0; k < decay.length; k++) {
            decay[k] = DECAY_FRACTIONS[k] * fission;
        }
    }

    public double decayHeat() {
        double sum = 0.0D;
        for (double group : decay) {
            sum += group;
        }
        return sum;
    }

    public double[] decayGroups() {
        return decay.clone();
    }

    public double heatCapacity() {
        return rated / FUEL_HEATUP_K_PER_TICK;
    }

    public double fuelK() {
        return fuelK;
    }

    public double cladK() {
        return cladK;
    }

    public double oxidation() {
        return oxidation;
    }

    public boolean breached() {
        return breached;
    }

    public boolean film() {
        return film;
    }

    public void setFuelK(double kelvin) {
        fuelK = kelvin;
        cladK = Math.max(cladK, kelvin - 0.1D * FUEL_RATED_RISE_K);
    }

    public void write(CompoundTag tag) {
        if (fuelK > HeatTuning.AMBIENT_TEMPERATURE + 0.5D || cladK > HeatTuning.AMBIENT_TEMPERATURE + 0.5D) {
            tag.putDouble(KEY_FUEL, fuelK);
            tag.putDouble(KEY_CLAD, cladK);
        }
        if (oxidation > 0.0D) {
            tag.putDouble(KEY_OXIDATION, oxidation);
        }
        if (decayHeat() > 0.0D) {
            tag.putLongArray(KEY_DECAY, Arrays.stream(decay).mapToLong(Double::doubleToRawLongBits).toArray());
        }
        if (film) {
            tag.putBoolean(KEY_FILM, true);
        }
        if (breached) {
            tag.putBoolean(KEY_BREACHED, true);
        }
        if (stamp != Long.MIN_VALUE) {
            tag.putLong(KEY_STAMP, stamp);
        }
    }

    public void read(CompoundTag tag) {
        fuelK = tag.contains(KEY_FUEL) ? tag.getDouble(KEY_FUEL) : HeatTuning.AMBIENT_TEMPERATURE;
        cladK = tag.contains(KEY_CLAD) ? tag.getDouble(KEY_CLAD) : HeatTuning.AMBIENT_TEMPERATURE;
        oxidation = tag.getDouble(KEY_OXIDATION);
        long[] packed = tag.getLongArray(KEY_DECAY);
        for (int k = 0; k < decay.length; k++) {
            decay[k] = k < packed.length ? Double.longBitsToDouble(packed[k]) : 0.0D;
        }
        film = tag.getBoolean(KEY_FILM);
        breached = tag.getBoolean(KEY_BREACHED);
        stamp = tag.contains(KEY_STAMP) ? tag.getLong(KEY_STAMP) : Long.MIN_VALUE;
    }

    public static void removeFrom(CompoundTag tag) {
        tag.remove(KEY_FUEL);
        tag.remove(KEY_CLAD);
        tag.remove(KEY_OXIDATION);
        tag.remove(KEY_DECAY);
        tag.remove(KEY_FILM);
        tag.remove(KEY_BREACHED);
        tag.remove(KEY_STAMP);
    }
}
