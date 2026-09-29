package net.multyfora.sta.heat;

public final class HeatTuning {
    public static final double AMBIENT_TEMPERATURE = 293.15D;
    public static final double MAX_TEMPERATURE = 1000.0D;
    public static final double COOLING_RATE = 0.02D;
    public static final int MAX_HEATABLE_BLOCKS = 10000;
    public static final int SEARCH_BLOCKS_PER_TICK = 1024;
    public static final int MAX_SEARCH_RANGE = 128;
    public static final int REVALIDATE_INTERVAL = 40;
    public static final double CONDUCTION_RATE = 0.2D;
    public static final int CONDUCTION_INTERVAL = 20;
    public static final double BOILING_POINT = 373.15D;
    public static final int BOIL_DURATION_TICKS = 100;
    public static final double BOIL_PROGRESS_PER_TICK = 1.0D / BOIL_DURATION_TICKS;
    public static final int BOILING_PARTICLE_BUDGET = 16;
    public static final int EVAPORATION_SEARCH_PER_TICK = 512;
    public static final int EVAPORATION_BLOCKS_PER_TICK = 2048;
    public static final int EVAPORATION_MAX_DEFERRALS = 3;
    public static final int EVAPORATION_PARTICLE_BUDGET = 96;
    public static final double AMBIENT_PRESSURE = 101.325D;
    public static final double TANK_MIN_PRESSURE = WaterPhysics.TRIPLE_POINT_KPA;
    public static final double TANK_MAX_PRESSURE = 5000.0D;
    public static final int TANK_STEAM_INTERVAL = 4;
    public static final double TANK_PASSIVE_TEMPERATURE = 323.15D;
    public static final double TANK_HEATED_TEMPERATURE = 393.15D;
    public static final double TANK_SUPERHEATED_TEMPERATURE = 453.15D;
    public static final double TANK_HEATING_RATE = 0.5D;
    public static final int TANK_HEAT_SCAN_INTERVAL = 20;
    public static final double TANK_COOLING_RATE = 1.0D;
    public static final int TANK_BOIL_ONSET_TICKS = 10;
    public static final int TANK_BOIL_DRAIN_INTERVAL = 4;
    public static final double TANK_SYNC_EPSILON = 0.05D;

    private HeatTuning() {
    }
}
