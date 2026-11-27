package net.multyfora.sta.generator;

public final class GeneratorTuning {

    public static final int MAX_WIDTH = 5;
    public static final int MAX_LENGTH = 10;

    public static final double SU_PER_BLOCK = 4096.0D;
    public static final double FE_PER_SU = 0.125D;
    public static final int BUFFER_TICKS = 40;
    public static final int TRANSFER_TICKS = 4;

    public static final double FILL_LOW = 0.5D;
    public static final double FILL_HIGH = 0.9D;
    public static final double DEMAND_STEP = 0.03D;
    public static final int DEMAND_INTERVAL = 5;
    public static final double LOAD_MARGIN = 0.999D;

    public static final int DEFAULT_MOTOR_RPM = 64;
    public static final int MAX_MOTOR_RPM = 256;
    public static final double MOTOR_IDLE_FRACTION = 0.02D;
    public static final double MOTOR_FILL_TARGET = 0.5D;
    public static final double MOTOR_FILL_GAIN = 1.0D;
    public static final double MOTOR_INCOME_RATE = 1.0D / 40.0D;
    public static final double MOTOR_FILL_RATE = 1.0D / 20.0D;
    public static final double MOTOR_SHARE_RATE = 1.0D / 40.0D;
    public static final double MOTOR_DEADBAND = 0.02D;
    public static final double MOTOR_JUMP = 0.15D;
    public static final int MOTOR_HOLD_TICKS = 40;
    public static final double MOTOR_START_FILL = 0.05D;
    public static final int MOTOR_RESTART_DELAY = 40;

    public static final int SYNC_INTERVAL = 10;

    private GeneratorTuning() {
    }
}
