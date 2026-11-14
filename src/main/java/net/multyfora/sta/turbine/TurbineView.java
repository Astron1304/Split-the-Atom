package net.multyfora.sta.turbine;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.heat.HeatTuning;

import net.minecraft.nbt.CompoundTag;

public record TurbineView(double inletPressure, double inletKelvin, int hpFlow, double hpKw,
        double crossoverPressure, double crossoverQuality, int lpFlow, double lpKw, double hoodPressure,
        int exhausted, double kilowatts, double rpm, @Nullable String problem) {

    public static final TurbineView EMPTY = new TurbineView(HeatTuning.AMBIENT_PRESSURE, HeatTuning.AMBIENT_TEMPERATURE,
            0, 0.0D, HeatTuning.AMBIENT_PRESSURE, 1.0D, 0, 0.0D, HeatTuning.AMBIENT_PRESSURE, 0, 0.0D, 0.0D, null);

    public static TurbineView of(TurbineSize size, TurbineSteamPath steam, TurbinePorts ports,
            @Nullable TurbineGeneratorBlockEntity generator) {
        double kilowatts = generator == null ? 0.0D : generator.rotor().powerKw();
        double rpm = generator == null ? 0.0D : Math.abs(generator.getSpeed());
        return new TurbineView(round(steam.inletPressure()), round(steam.inletKelvin()), steam.hpFlow(),
                round(steam.hpKw()), round(steam.crossoverPressure()), Math.round(steam.crossoverQuality() * 100.0D) / 100.0D,
                steam.lpFlow(), round(steam.lpKw()), Math.round(steam.hoodPressure() * 10.0D) / 10.0D, steam.exhausted(),
                round(kilowatts), rpm, problem(size, steam, ports, kilowatts, rpm));
    }

    @Nullable
    private static String problem(TurbineSize size, TurbineSteamPath steam, TurbinePorts ports, double kilowatts,
            double rpm) {
        if (ports.exhaustStatus() == TurbinePorts.Status.NO_PIPE && steam.hood() > 0) {
            return "exhaust_blocked";
        }
        if (steam.hood() >= size.hoodCapacity() * 0.9D) {
            return "exhaust_full";
        }
        if (ports.inletStatus() == TurbinePorts.Status.NO_PIPE && steam.admitted() == 0) {
            return "no_inlet_pipe";
        }
        if (ports.inletStatus() == TurbinePorts.Status.NOTHING_ON_PIPE && steam.admitted() == 0) {
            return "no_supply";
        }
        if (ports.exhaustStatus() == TurbinePorts.Status.NO_PIPE) {
            return "no_exhaust_pipe";
        }
        if (ports.exhaustStatus() == TurbinePorts.Status.NOTHING_ON_PIPE && steam.exhausted() == 0) {
            return "no_sink";
        }
        if (ports.exhaustStatus() == TurbinePorts.Status.VENTING && steam.exhausted() > 0) {
            return "venting";
        }
        if (steam.hpFlow() == 0 && steam.lpFlow() == 0) {
            return "no_flow";
        }
        if (size.vaned() < size.stages()) {
            return "missing_vanes";
        }
        if (kilowatts > 0.0D && rpm + TurbineTuning.SPEED_STEP < TurbineRotor.targetRpm(size, kilowatts)) {
            return "spinning_up";
        }
        return null;
    }

    private static double round(double value) {
        return Math.round(value);
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("Inlet", inletPressure);
        tag.putDouble("InletT", inletKelvin);
        tag.putInt("HpFlow", hpFlow);
        tag.putDouble("HpKw", hpKw);
        tag.putDouble("Crossover", crossoverPressure);
        tag.putDouble("Quality", crossoverQuality);
        tag.putInt("LpFlow", lpFlow);
        tag.putDouble("LpKw", lpKw);
        tag.putDouble("Hood", hoodPressure);
        tag.putInt("Exhausted", exhausted);
        tag.putDouble("Kw", kilowatts);
        tag.putDouble("Rpm", rpm);
        if (problem != null) {
            tag.putString("Problem", problem);
        }
        return tag;
    }

    public static TurbineView read(CompoundTag tag) {
        if (tag.isEmpty()) {
            return EMPTY;
        }
        return new TurbineView(tag.getDouble("Inlet"), tag.getDouble("InletT"), tag.getInt("HpFlow"),
                tag.getDouble("HpKw"), tag.getDouble("Crossover"), tag.getDouble("Quality"), tag.getInt("LpFlow"),
                tag.getDouble("LpKw"), tag.getDouble("Hood"), tag.getInt("Exhausted"), tag.getDouble("Kw"),
                tag.getDouble("Rpm"), tag.contains("Problem") ? tag.getString("Problem") : null);
    }
}
