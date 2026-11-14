package net.multyfora.sta.turbine;

public final class TurbineTuning {

    public static final double DESIGN_INLET_PRESSURE = 7000.0D;
    public static final double DESIGN_CROSSOVER_PRESSURE = 700.0D;
    public static final double DESIGN_EXHAUST_PRESSURE = 10.0D;
    public static final double LP_ONLY_INLET_PRESSURE = 1000.0D;
    public static final int FLOW_PER_STAGE = 50;
    public static final int MAX_BLADING = 16;

    public static final double GOVERNOR_FLOW_LIMIT = 1.2D;

    public static final double CHEST_VOLUME = 6.0D;
    public static final double CROSSOVER_VOLUME = 20.0D;
    public static final double HOOD_VOLUME = 20.0D;

    public static final double STAGE_EFFICIENCY_MAX = 0.65D;
    public static final double STAGE_EFFICIENCY_LOSS = 0.25D;
    public static final double MECHANICAL_EFFICIENCY = 0.97D;
    public static final double UNVANED_STAGE_EFFICIENCY = 0.3D;

    public static final double SU_PER_KW = 155.0D;

    public static final double MIN_POWER_FRACTION = 0.02D;
    public static final double MIN_RUN_FRACTION = 0.25D;
    public static final double SPOOL_UP_SECONDS = 8.0D;
    public static final double COAST_DOWN_SECONDS = 12.0D;
    public static final double POWER_SMOOTHING_TICKS = 10.0D;
    public static final int SPEED_STEP = 4;
    public static final int SPEED_UPDATE_INTERVAL = 20;
    public static final int KINETIC_UPDATE_INTERVAL = 5;
    public static final double CAPACITY_UPDATE_FRACTION = 0.03D;

    public static final int PORT_SCAN_INTERVAL = 10;
    public static final int PORT_SCAN_BUDGET = 64;
    public static final int STRUCTURE_CHECK_INTERVAL = 40;
    public static final int SYNC_INTERVAL = 10;
    public static final int POWER_REPORT_TIMEOUT = 2;
    public static final int RUN_SOUND_INTERVAL = 30;

    private TurbineTuning() {
    }
}
