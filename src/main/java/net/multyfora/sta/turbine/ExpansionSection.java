package net.multyfora.sta.turbine;

import net.multyfora.sta.heat.SteamCycle;
import net.multyfora.sta.heat.WaterPhysics;

import net.minecraft.util.Mth;

public record ExpansionSection(int stages, double flowCoefficient, double efficiency) {

    public record Result(double flow, double kilowatts, double exitKelvin, double exitQuality) {
    }

    public static ExpansionSection designedFor(int stages, int vaned, double designFlow, double inletKPa,
            double exitKPa) {
        double coefficient = designFlow / Math.sqrt(inletKPa * inletKPa - exitKPa * exitKPa);
        int n = Math.max(1, stages);
        double bladed = TurbineTuning.STAGE_EFFICIENCY_MAX * (1.0D - TurbineTuning.STAGE_EFFICIENCY_LOSS / n);
        double vanes = (vaned + TurbineTuning.UNVANED_STAGE_EFFICIENCY * (n - vaned)) / n;
        return new ExpansionSection(stages, coefficient, bladed * vanes);
    }

    public double swallowing(double inletKPa, double exitKPa) {
        if (inletKPa <= exitKPa) {
            return 0.0D;
        }
        return flowCoefficient * Math.sqrt(inletKPa * inletKPa - exitKPa * exitKPa);
    }

    public Result expand(double flow, double inletKelvin, double inletQuality, double inletKPa, double exitKPa) {
        SteamCycle.Expansion ideal = SteamCycle.expand(inletKelvin, inletKPa, exitKPa);
        double quality = Mth.clamp(inletQuality, 0.0D, 1.0D);
        double work = ideal.workKjPerKg() * quality * efficiency;

        double inletSaturation = WaterPhysics.boilingPointKelvin(inletKPa);
        double inletEnthalpy = ideal.inletEnthalpyKjPerKg() - (1.0D - quality) * SteamCycle.latentHeat(inletSaturation);
        double exitEnthalpy = inletEnthalpy - work;
        double exitSaturation = WaterPhysics.boilingPointKelvin(exitKPa);
        double vapour = SteamCycle.saturatedVapourEnthalpy(exitSaturation);
        double exitKelvin = exitSaturation;
        double exitQuality;
        if (exitEnthalpy >= vapour) {
            exitQuality = 1.0D;
            exitKelvin = exitSaturation + (exitEnthalpy - vapour) / SteamCycle.VAPOUR_SPECIFIC_HEAT;
        } else {
            exitQuality = Mth.clamp((exitEnthalpy - SteamCycle.saturatedLiquidEnthalpy(exitSaturation))
                    / SteamCycle.latentHeat(exitSaturation), 0.0D, 1.0D);
        }
        double kilowatts = SteamCycle.shaftPowerKw(SteamCycle.massFlowKgPerSecond(flow), work, 1.0D);
        return new Result(flow, kilowatts, exitKelvin, exitQuality);
    }
}
