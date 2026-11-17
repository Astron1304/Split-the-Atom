package net.multyfora.sta.centrifuge;

import net.multyfora.sta.fuel.Enrichment;

public final class CentrifugeTuning {

    public static final float STRESS_IMPACT = 6.0F;

    public static final float MIN_SPEED = 32.0F;

    public static final float WORK_PER_OPERATION = 6400.0F;

    public static final double SEPARATION_FACTOR = 1.5D;

    public static final float MAX_ENRICHMENT = 90.0F;

    public static final int FEED_PER_PASS = 2;

    public static final int MIN_WASTE = 3;

    public static final int MAX_WASTE = 15;

    private CentrifugeTuning() {
    }

    public static float enrich(float percent) {
        double ratio = percent / (100.0D - percent) * SEPARATION_FACTOR;
        return (float) Math.min(MAX_ENRICHMENT, ratio / (1.0D + ratio) * 100.0D);
    }

    public static float firstPass() {
        return enrich(Enrichment.NATURAL);
    }
}
