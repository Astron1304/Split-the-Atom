package net.multyfora.sta.tank;

public record TankColumn(float liquidMin, float liquidMax, float vapourMin, float vapourMax) {

    public static final TankColumn EMPTY = new TankColumn(0.0F, 0.0F, 0.0F, 0.0F);

    private static final float CAP_HEIGHT = 1 / 4f;
    private static final float MIN_PUDDLE_HEIGHT = 1 / 16f;
    private static final float HULL_WIDTH = 1 / 16f + 1 / 128f;

    public static float floor() {
        return CAP_HEIGHT + MIN_PUDDLE_HEIGHT;
    }

    public static float interior(int height) {
        return Math.max(0.0F, height - 2 * CAP_HEIGHT - MIN_PUDDLE_HEIGHT);
    }

    public static float ceiling(int height) {
        return floor() + interior(height);
    }

    public static float hullWidth() {
        return HULL_WIDTH;
    }

    public static TankColumn of(int height, int liquidAmount, int steamAmount, int capacity) {
        float interior = interior(height);
        int total = liquidAmount + steamAmount;
        if (capacity <= 0 || interior <= 0.0F || total <= 0) {
            return EMPTY;
        }

        float bottom = floor();
        float top = bottom + interior;
        float fill = Math.min(1.0F, (float) total / capacity) * interior;
        float liquidHeight = fill * (liquidAmount / (float) total);
        float vapourHeight = fill - liquidHeight;

        return new TankColumn(bottom, bottom + liquidHeight, top - vapourHeight, top);
    }

    public boolean hasLiquid() {
        return liquidMax > liquidMin;
    }

    public boolean hasVapour() {
        return vapourMax > vapourMin;
    }

    public boolean isEmpty() {
        return !hasLiquid() && !hasVapour();
    }
}
