package net.multyfora.sta.tower;

import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.SteamCycle;

public final class CoolingTowerTuning {

    public static final int MAX_FALL = 8;

    public static final int SPRAY_RATE = 100;

    public static final int MAX_HEADER = 64;

    public static final int BASIN_CAPACITY = 8000;

    public static final int BASIN_SHOWS_WATER = 100;

    public static final double FALL_TRANSFER = 0.3D;

    public static final double WET_BULB = HeatTuning.AMBIENT_TEMPERATURE - 4.0D;

    public static final double EVAPORATION_HEAT = SteamCycle.REFERENCE_LATENT_HEAT;

    public static final double BASIN_LOSS = 0.002D;

    public static final int SCAN_INTERVAL = 20;

    public static final int PIPE_SCAN_BUDGET = 256;

    public static final int DRAFT_LINK = 6;

    public static final int DRAFT_MARGIN = 16;

    public static final int DRAFT_MAX_SPAN = 96;

    public static final int DRAFT_HEADROOM = 128;

    public static final int DRAFT_SCAN_FAST = 60000;

    public static final int DRAFT_SCAN_TICKS = 80;

    public static final int DRAFT_SCAN_REST = 20;

    public static final double DRAFT_FULL_RISE = 80.0D;

    public static final double DRAFT_FLOOR = 0.1D;

    public static final double DRAFT_CEILING = 1.2D;

    public static final double DRAFT_UNKNOWN = 0.5D;

    public static final double DRAFT_POOR = 0.45D;

    private CoolingTowerTuning() {
    }
}
