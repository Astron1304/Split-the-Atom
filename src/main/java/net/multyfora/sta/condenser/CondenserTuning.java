package net.multyfora.sta.condenser;

import net.multyfora.sta.heat.HeatTuning;

public final class CondenserTuning {

    public static final int CONDENSE_PER_BLOCK = 10;

    public static final double FULL_LOAD_RISE = 15.0D;

    public static final double BLOCK_CONDUCTANCE = CONDENSE_PER_BLOCK * HeatTuning.TANK_LATENT_HEAT / FULL_LOAD_RISE;

    public static final int COOLANT_PER_BLOCK = 25;

    public static final double COOLANT_SUPPLY_TEMPERATURE = HeatTuning.AMBIENT_TEMPERATURE;

    public static final int STEAM_PER_BLOCK = 100;

    public static final int HOTWELL_PER_BLOCK = 1000;

    public static final double BACKED_UP = 2.0D * HeatTuning.AMBIENT_PRESSURE;

    public static final int PIPE_SCAN_BUDGET = 256;

    public static final int SYNC_INTERVAL = 10;

    private CondenserTuning() {
    }
}
