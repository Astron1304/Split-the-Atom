package net.multyfora.sta.reactor;

public final class MeltdownTuning {

    public static final double SECONDS_PER_TICK = 0.05D;

    public static final double[] DELAYED_FRACTIONS = { 0.033D, 0.219D, 0.196D, 0.395D, 0.115D, 0.042D };
    public static final double[] DELAYED_LAMBDAS = { 0.0124D, 0.0305D, 0.111D, 0.301D, 1.14D, 3.01D };

    public static final double POWER_DEFECT_DOLLARS = 3.0D;
    public static final double RESTRAINED_LIMIT_DOLLARS = 0.9D;
    public static final double PROMPT_DOLLARS = 0.98D;
    public static final double SHUTDOWN_MARGIN_DOLLARS = 5.0D;
    public static final double SHIM_ZONE = 0.05D;
    public static final double VOID_DOLLARS = 3.0D;
    public static final double DRY_CORE_DOLLARS = 20.0D;
    public static final double SOURCE_FRACTION = 1.0E-4D;
    public static final double UNRESTRAINED_BASE_DOLLARS = 1.0D;
    public static final double UNRESTRAINED_DOLLARS_PER_MULTIPLICATION = 3.0D;
    public static final double MAX_EXCESS_DOLLARS = 30.0D;
    public static final double ROD_HOLD_FRACTION = 0.005D;
    public static final double PROMPT_SUBSTEP_DOLLARS = 0.9D;
    public static final int PROMPT_SUBSTEPS = 20;
    public static final double VOID_SMOOTHING = 0.05D;
    public static final double PERIOD_SMOOTHING = 0.025D;

    public static final double[] DECAY_FRACTIONS = { 0.0329D, 0.0208D, 0.0135D, 0.0076D, 0.0066D, 0.0081D };
    public static final double[] DECAY_SECONDS = { 1.0D, 10.0D, 100.0D, 1000.0D, 1.0E4D, 1.0E6D };
    public static final double DECAY_BUILDUP_SPEEDUP = 3900.0D;

    public static final double FUEL_RATED_RISE_K = 400.0D;
    public static final double GAP_SHARE = 0.9D;
    public static final double FUEL_HEATUP_K_PER_TICK = 4.4D;
    public static final double WET_FACTOR = 9.0D;
    public static final double FILM_FACTOR = 0.5D;
    public static final double CLAD_RELAX = 0.3D;
    public static final double NATURAL_CHF = 0.7D;
    public static final double DRY_NEIGHBOUR_SHARE = 0.85D;
    public static final double DRY_FACTOR = 0.004D;
    public static final double DRY_RADIATION_K = 1200.0D;
    public static final double CHF_SUBCOOLED = 2.2D;
    public static final double CHF_SATURATED = 1.6D;
    public static final double REWET_SUPERHEAT_K = 250.0D;

    public static final double CLAD_BURST_K = 1100.0D;
    public static final double OXIDATION_ONSET_K = 1000.0D;
    public static final double BAKER_JUST_RATE = 525.0D;
    public static final double BAKER_JUST_KELVIN = 22853.0D;
    public static final double OXIDATION_FLOOR = 0.02D;
    public static final double BREACHED_OXIDATION = 1.5D;
    public static final double STARVED_STEAM = 0.1D;
    public static final double OXIDATION_HEAT_SECONDS = 43.0D;
    public static final double HYDROGEN_PER_ROD = 16700.0D;
    public static final double ABSORBER_MELT_K = 1200.0D;
    public static final double CLAD_MELT_K = 2100.0D;
    public static final double CLAD_MELT_MAX_OXIDATION = 0.6D;
    public static final double FUEL_MELT_K = 2800.0D;

    public static final double RIA_FAIL_FRESH = 170.0D;
    public static final double RIA_FAIL_SPENT = 100.0D;
    public static final double RIA_FRAGMENT = 230.0D;
    public static final double FCI_EFFICIENCY = 0.04D;

    public static final double GAP_RELEASE = 0.05D;
    public static final double MELT_RELEASE = 0.3D;
    public static final double EJECTED_RELEASE = 0.5D;
    public static final double CORIUM_RELEASE_PER_SECOND = 2.0E-4D;
    public static final double RELEASE_REFERENCE = 50.0D;
    public static final double RELEASE_RADIUS = 12.0D;
    public static final double RELEASE_MAX_RADIUS = 64.0D;
    public static final double RELEASE_HALF_LIFE_DAYS = 30.0D * 365.0D;
    public static final double RELEASE_SHORT_HALF_LIFE_DAYS = 8.0D;
    public static final int RELEASE_INTERVAL = 100;

    public static final double VAT_RELIEF_KPA = 17200.0D;
    public static final double VAT_RESEAT = 0.95D;
    public static final double VAT_RUPTURE_KPA = 24000.0D;
    public static final double RELIEF_MB_PER_TICK = 250.0D;
    public static final double RELIEF_HYDROGEN_PER_TICK = 0.05D;
    public static final double GAS_CONSTANT = 8.314D;

    public static final double EXPLOSION_REFERENCE_KJ = 3.0E5D;
    public static final float EXPLOSION_MIN = 2.0F;
    public static final float EXPLOSION_MAX = 14.0F;

    public static final double HYDROGEN_MOLAR_VOLUME = 0.024D;
    public static final double HYDROGEN_FLAMMABLE = 0.04D;
    public static final double HYDROGEN_SPARK = 0.08D;
    public static final double HYDROGEN_DETONATION = 0.18D;
    public static final double HYDROGEN_UPPER_LIMIT = 0.75D;
    public static final double HYDROGEN_OPEN_SHARE = 0.1D;
    public static final double HOT_TO_MINE_K = 600.0D;
    public static final double HYDROGEN_HEAT_KJ = 242.0D;
    public static final double DEFLAGRATION_YIELD = 0.35D;
    public static final double SPARK_CHANCE_PER_SECOND = 0.02D;
    public static final int HYDROGEN_FILL_LIMIT = 4096;
    public static final int HYDROGEN_RESCAN = 100;
    public static final double HYDROGEN_OPEN_TAU = 100.0D;
    public static final double HYDROGEN_ENCLOSED_TAU = 18000.0D;
    public static final double HYDROGEN_FORGET = 1.0D;

    public static final double CORIUM_SOLIDUS_K = 1800.0D;
    public static final double CORIUM_LIQUIDUS_K = 2300.0D;
    public static final double CORIUM_HOT_K = 1000.0D;
    public static final double CORIUM_QUENCH_TICKS = 600.0D;
    public static final double CORIUM_WATER_TICKS = 300.0D;
    public static final double CORIUM_CONTACT_TICKS = 200.0D;
    public static final double CORIUM_RADIATION = 1.5E-5D;
    public static final double CORIUM_DOWNWARD = 0.3D;
    public static final double ABLATION_KJ_PER_HARDNESS = 2.5E6D;
    public static final double ABLATION_MIN_HARDNESS = 0.3D;
    public static final double ABLATION_MAX_HARDNESS = 25.0D;
    public static final double WATER_BLOCK_KJ = 4.25E5D;
    public static final double CORIUM_FCI_CHANCE = 0.15D;
    public static final double CORIUM_SPREAD_MASS = 4.0D;
    public static final int CORIUM_MOVE_INTERVAL = 10;
    public static final double CORIUM_EXPOSURE = 10.0D;
    public static final double CORIUM_RANGE = 32.0D;

    public static final double RECOVERED_K = 700.0D;

    private MeltdownTuning() {
    }

    public static double decayShare() {
        double share = 0.0D;
        for (double fraction : DECAY_FRACTIONS) {
            share += fraction;
        }
        return share;
    }

    public static double enthalpyCalPerGram(double kelvin) {
        if (kelvin <= 2000.0D) {
            return 0.058D * Math.max(0.0D, kelvin - 293.15D);
        }
        if (kelvin <= 3120.0D) {
            return 99.0D + 0.0696D * (kelvin - 2000.0D);
        }
        return 239.0D + 0.12D * (kelvin - 3120.0D);
    }

    public static double failureEnthalpy(float burnup) {
        return RIA_FAIL_FRESH - (RIA_FAIL_FRESH - RIA_FAIL_SPENT) * Math.clamp(burnup, 0.0F, 1.0F);
    }

    public static double bakerJust(double kelvin) {
        return kelvin < OXIDATION_ONSET_K ? 0.0D : BAKER_JUST_RATE * Math.exp(-BAKER_JUST_KELVIN / kelvin);
    }

    public static float explosionPower(double kilojoules) {
        if (kilojoules <= 0.0D) {
            return 0.0F;
        }
        double power = 4.0D * Math.cbrt(kilojoules / EXPLOSION_REFERENCE_KJ);
        return (float) Math.min(EXPLOSION_MAX, Math.max(EXPLOSION_MIN, power));
    }
}
