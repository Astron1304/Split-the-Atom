package net.multyfora.sta.burns;

import net.minecraft.util.Mth;

public final class BurnTuning {

    public static final float DAMAGE = 1.0F;
    public static final int[] INTERVALS = {40, 30, 22, 16};
    public static final int MAX_AMPLIFIER = INTERVALS.length - 1;

    public static final int SCAN_INTERVAL = 10;
    public static final int TICKS_PER_LEVEL = 200;
    public static final int BASE_DURATION = 100;
    public static final int DURATION_PER_EXPOSED_TICK = 3;
    public static final int MAX_DURATION = 6000;
    public static final int RECOVERY_PER_SCAN = SCAN_INTERVAL / 2;

    public static final float JET_DAMAGE_MIN = 1.5F;
    public static final float JET_DAMAGE_MAX = 4.0F;
    public static final float PUFF_DAMAGE = 1.0F;
    public static final float CLOUD_DAMAGE = 3.0F;
    public static final float BLAST_DAMAGE = 24.0F;
    public static final int BLAST_EXPOSURE = 100;

    public static final int JET_LINGER = 10;
    public static final double JET_ROOT_RADIUS = 0.25D;
    public static final double JET_RADIUS_PER_SIZE = 0.3D;
    public static final double JET_SPREAD = 0.25D;
    public static final double BODY_SLACK = 0.3D;

    public static final double PUFF_REACH = 1.5D;
    public static final double PUFF_SIZE = 0.4D;

    public static final int CLOUD_LINGER = 100;
    public static final double CLOUD_EXTRA_RADIUS = 1.5D;

    private BurnTuning() {
    }

    public static int interval(int amplifier) {
        return INTERVALS[Mth.clamp(amplifier, 0, MAX_AMPLIFIER)];
    }

    public static int amplifier(int exposure) {
        return Math.min(MAX_AMPLIFIER, exposure / TICKS_PER_LEVEL);
    }

    public static int duration(int exposure) {
        return Math.min(MAX_DURATION, BASE_DURATION + exposure * DURATION_PER_EXPOSED_TICK);
    }
}
