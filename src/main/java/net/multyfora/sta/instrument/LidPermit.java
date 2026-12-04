package net.multyfora.sta.instrument;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.heat.HeatTuning;

public final class LidPermit {

    public static final double RODS_IN_PERCENT = 99.5D;
    public static final double DRAINED_PERCENT = 0.5D;
    public static final double DEPRESSURISED_KPA = 5.0D;
    public static final double FUEL_COOL_C = 100.0D;
    public static final double HYDROGEN_MOL = 1.0D;

    private LidPermit() {
    }

    @Nullable
    public static SystemReading of(@Nullable SystemReading reactor) {
        if (reactor == null || reactor.kind() != SystemKind.REACTOR) {
            return null;
        }
        double rods = reactor.value(Channel.ROD_INSERTION);
        double coolant = reactor.value(Channel.COOLANT_LEVEL);
        double pressure = reactor.value(Channel.PRESSURE);
        double clad = reactor.value(Channel.CLADDING_TEMPERATURE);
        double hydrogen = reactor.value(Channel.VESSEL_HYDROGEN);
        boolean rodsOut = rods < RODS_IN_PERCENT;
        boolean flooded = coolant > DRAINED_PERCENT;
        boolean pressurised = pressure > HeatTuning.AMBIENT_PRESSURE + DEPRESSURISED_KPA;
        boolean fuelHot = clad >= FUEL_COOL_C;
        boolean gas = hydrogen >= HYDROGEN_MOL;
        return SystemReading.builder(SystemKind.REACTOR_LID)
                .value(Channel.ROD_INSERTION, rods, 100.0D)
                .value(Channel.COOLANT_LEVEL, coolant, 100.0D)
                .value(Channel.PRESSURE, pressure, reactor.max(Channel.PRESSURE))
                .value(Channel.CLADDING_TEMPERATURE, clad, reactor.max(Channel.CLADDING_TEMPERATURE))
                .value(Channel.VESSEL_HYDROGEN, hydrogen, reactor.max(Channel.VESSEL_HYDROGEN))
                .alarm(Alarm.LID_RODS_OUT, rodsOut)
                .alarm(Alarm.LID_FLOODED, flooded)
                .alarm(Alarm.LID_PRESSURISED, pressurised)
                .alarm(Alarm.LID_FUEL_HOT, fuelHot)
                .alarm(Alarm.LID_HYDROGEN, gas)
                .alarm(Alarm.LID_SAFE, !rodsOut && !flooded && !pressurised && !fuelHot && !gas)
                .build();
    }
}
