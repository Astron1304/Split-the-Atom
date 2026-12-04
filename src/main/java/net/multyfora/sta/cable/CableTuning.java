package net.multyfora.sta.cable;

public final class CableTuning {

    public static final int MAX_WALK = 2048;
    public static final int MAX_DEPTH = 16;
    public static final int RETRY_TICKS = 20;

    public static final int PULL_PER_TICK = 65536;

    public static final int RATE_WINDOW = 20;
    public static final int LIVE_TICKS = 40;

    public static final boolean SHOCK_NEEDS_POWER = true;
    public static final int SHOCK_COOLDOWN = 10;
    public static final int IDLE_COOLDOWN = 5;
    public static final float SHOCK_BASE_DAMAGE = 2.0F;
    public static final float SHOCK_DAMAGE_PER_DECADE = 1.5F;
    public static final float SHOCK_MAX_DAMAGE = 8.0F;
    public static final double SHOCK_KNOCKBACK = 0.45D;
    public static final double TOUCH_REACH = 0.05D;
    public static final double STEEL_REACH = 0.1D;

    private CableTuning() {
    }
}
