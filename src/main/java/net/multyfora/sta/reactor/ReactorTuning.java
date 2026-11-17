package net.multyfora.sta.reactor;

import net.multyfora.sta.fuel.Enrichment;

import net.minecraft.util.Mth;

public final class ReactorTuning {

    public static final int SCAN_INTERVAL = 20;

    public static final float REFERENCE_ENRICHMENT = 3.0F;

    public static final double ROD_POWER = 6000.0D;

    public static final double NEIGHBOUR_MULTIPLICATION = 0.25D;

    public static final double CONTROL_ABSORPTION_SIDE = 0.5D;
    public static final double CONTROL_ABSORPTION_CORNER = 0.25D;

    public static final double FULL_POWER_KELVIN = 563.15D;
    public static final double NO_POWER_KELVIN = 598.15D;

    public static final double STEAM_GENERATOR_CONDUCTANCE = 200.0D;

    public static final int PIPE_HOLDS = 125;
    public static final int BUNDLE_HOLDS = 25;

    public static final double COOLANT_FLOW_PER_RPM = 4.0D;

    public static final double HEAT_LOSS_PER_TICK = 0.00001D;

    public static final int PRESSURE_HOLD_TICKS = 60;
    public static final double PRESSURE_BLEED_PER_TICK = 0.05D;

    public static final int BOIL_INTERVAL = 10;
    public static final int BOIL_PARTICLES = 3;

    public static final int MELTDOWN_TICKS = 900;
    public static final double RUNAWAY_DOUBLING_TICKS = 100.0D;
    public static final double MELTDOWN_YIELD_PER_ROD = 0.35D;

    private ReactorTuning() {
    }

    public static double reactivity(double kelvin) {
        return Mth.clamp((NO_POWER_KELVIN - kelvin) / (NO_POWER_KELVIN - FULL_POWER_KELVIN), 0.0D, 1.0D);
    }

    public static double runaway(int excursion) {
        return Math.pow(2.0D, excursion / RUNAWAY_DOUBLING_TICKS);
    }

    public static float meltdownYield(double corePower) {
        return (float) (MELTDOWN_YIELD_PER_ROD * corePower / ROD_POWER);
    }

    public static double enrichmentFactor(Float enrichment) {
        float percent = enrichment == null ? REFERENCE_ENRICHMENT : Math.max(Enrichment.NATURAL, enrichment);
        return percent / REFERENCE_ENRICHMENT;
    }
}
