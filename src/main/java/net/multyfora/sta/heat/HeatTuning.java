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

    private HeatTuning() {
    }
}
