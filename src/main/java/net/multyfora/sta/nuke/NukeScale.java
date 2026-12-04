package net.multyfora.sta.nuke;

public final class NukeScale {

    public static final float MIN_POWER = 0.01F;
    public static final float MAX_POWER = 10000.0F;

    public static final double SOUND_SPEED = 120.0D;
    public static final double SEISMIC_SPEED = 3.2D * SOUND_SPEED;
    private static final double SHOCK_STRONG = 28.0D;

    public static final double FIREBALL = 7.0D;
    public static final double CRATER = 8.0D;
    public static final double THERMAL = 28.0D;
    public static final double GLASS = 60.0D;
    public static final double CLOUD = 1.7D;

    private NukeScale() {
    }

    public static double scale(double power) {
        return Math.cbrt(power);
    }

    public static double cloudTimeScale(double power) {
        return Math.pow(scale(power), 0.25D);
    }

    public static double shockRadius(double power, double seconds) {
        if (seconds <= 0.0D) {
            return 0.0D;
        }
        double s = scale(power);
        double theta = seconds / s;
        return s * (SOUND_SPEED * theta + SHOCK_STRONG * Math.pow(theta, 0.4D));
    }

    public static double shockArrival(double power, double distance) {
        if (distance <= 0.0D) {
            return 0.0D;
        }
        double lo = 0.0D;
        double hi = distance / SOUND_SPEED + 1.0D;
        for (int i = 0; i < 48; i++) {
            double mid = (lo + hi) * 0.5D;
            if (shockRadius(power, mid) < distance) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return hi;
    }

    public static double overpressure(double power, double distance) {
        double r = Math.max(distance, 0.5D) / (FIREBALL * scale(power));
        return 1.0D / (r * r * 0.7D + r * 0.3D);
    }
}
