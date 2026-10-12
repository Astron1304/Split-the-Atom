package net.multyfora.sta.heat;

import net.minecraft.util.Mth;

public final class SteamCycle {

    public static final double VAPOUR_SPECIFIC_HEAT = 2.08D;
    public static final double LIQUID_SPECIFIC_HEAT = 4.18D;
    public static final double ISENTROPIC_EXPONENT = 1.3D;
    public static final double REFERENCE_LATENT_HEAT = 2257.0D;
    public static final double REFERENCE_BOILING_POINT = 373.15D;
    public static final double CRITICAL_TEMPERATURE = 647.1D;
    public static final double LATENT_EXPONENT = 0.38D;
    public static final double GRAMS_PER_MBT = 1.0D;
    public static final int TICKS_PER_SECOND = 20;

    public record Expansion(double workKjPerKg, double exitKelvin, double exitQuality, double exitKPa,
            double exitEnthalpyKjPerKg, double inletEnthalpyKjPerKg) {
    }

    private SteamCycle() {
    }

    public static double latentHeat(double kelvin) {
        double t = Mth.clamp(kelvin, HeatTuning.AMBIENT_TEMPERATURE, CRITICAL_TEMPERATURE);
        double fraction = (CRITICAL_TEMPERATURE - t) / (CRITICAL_TEMPERATURE - REFERENCE_BOILING_POINT);
        return REFERENCE_LATENT_HEAT * Math.pow(Math.max(0.0D, fraction), LATENT_EXPONENT);
    }

    public static double saturatedLiquidEnthalpy(double kelvin) {
        return LIQUID_SPECIFIC_HEAT * (kelvin - WaterPhysics.ZERO_CELSIUS);
    }

    public static double saturatedVapourEnthalpy(double kelvin) {
        return saturatedLiquidEnthalpy(kelvin) + latentHeat(kelvin);
    }

    public static double vapourEnthalpy(double kelvin, double pressureKPa) {
        double saturation = WaterPhysics.boilingPointKelvin(pressureKPa);
        if (kelvin <= saturation) {
            return saturatedVapourEnthalpy(saturation);
        }
        return saturatedVapourEnthalpy(saturation) + VAPOUR_SPECIFIC_HEAT * (kelvin - saturation);
    }

    public static double liquidEntropy(double kelvin) {
        return LIQUID_SPECIFIC_HEAT * Math.log(kelvin / WaterPhysics.ZERO_CELSIUS);
    }

    public static double vapourEntropy(double kelvin, double pressureKPa) {
        double saturation = WaterPhysics.boilingPointKelvin(pressureKPa);
        if (kelvin <= saturation) {
            return saturatedVapourEntropy(saturation);
        }
        return saturatedVapourEntropy(saturation) + VAPOUR_SPECIFIC_HEAT * Math.log(kelvin / saturation);
    }

    public static double saturatedVapourEntropy(double kelvin) {
        return liquidEntropy(kelvin) + latentHeat(kelvin) / kelvin;
    }

    public static Expansion expand(double inletKelvin, double inletKPa, double outletKPa) {
        double p1 = Math.max(inletKPa, HeatTuning.TANK_MIN_PRESSURE);
        double p2 = Math.max(outletKPa, HeatTuning.TANK_MIN_PRESSURE);
        double saturation1 = WaterPhysics.boilingPointKelvin(p1);
        double t1 = Math.max(inletKelvin, saturation1);
        double h1 = vapourEnthalpy(t1, p1);

        if (p2 >= p1) {
            return new Expansion(0.0D, t1, 1.0D, p2, h1, h1);
        }

        double entropy1 = vapourEntropy(t1, p1);
        double saturation2 = WaterPhysics.boilingPointKelvin(p2);
        double idealKelvin = t1 * Math.pow(p2 / p1, (ISENTROPIC_EXPONENT - 1.0D) / ISENTROPIC_EXPONENT);

        double h2;
        double exitKelvin;
        double quality;
        if (idealKelvin >= saturation2) {
            h2 = vapourEnthalpy(idealKelvin, p2);
            exitKelvin = idealKelvin;
            quality = 1.0D;
        } else {
            double liquidEntropy = liquidEntropy(saturation2);
            double evaporationEntropy = latentHeat(saturation2) / saturation2;
            quality = Mth.clamp((entropy1 - liquidEntropy) / evaporationEntropy, 0.0D, 1.0D);
            h2 = saturatedLiquidEnthalpy(saturation2) + quality * latentHeat(saturation2);
            exitKelvin = saturation2;
        }

        double work = Math.max(0.0D, h1 - h2);
        return new Expansion(work, exitKelvin, quality, p2, h2, h1);
    }

    public static double massFlowKgPerSecond(double millibucketsPerTick) {
        return millibucketsPerTick * GRAMS_PER_MBT / 1000.0D * TICKS_PER_SECOND;
    }

    public static double shaftPowerKw(double massFlowKgPerSecond, double workKjPerKg, double efficiency) {
        return Math.max(0.0D, massFlowKgPerSecond * workKjPerKg * efficiency);
    }

    public static double cycleEfficiency(Expansion expansion, double feedwaterEnthalpyKjPerKg) {
        double heatAdded = expansion.inletEnthalpyKjPerKg() - feedwaterEnthalpyKjPerKg;
        if (heatAdded <= 0.0D) {
            return 0.0D;
        }
        return Mth.clamp(expansion.workKjPerKg() / heatAdded, 0.0D, 1.0D);
    }
}
