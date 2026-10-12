package net.multyfora.sta.heat;
//if you decide to change these numbers, god be with you
public final class WaterPhysics {

    public static final double MMHG_PER_KPA = 7.5006168D;

    public static final double ANTOINE_LOW_A = 8.07131D;
    public static final double ANTOINE_LOW_B = 1730.63D;
    public static final double ANTOINE_LOW_C = 233.426D;

    public static final double ANTOINE_HIGH_A = 8.14019D;
    public static final double ANTOINE_HIGH_B = 1810.94D;
    public static final double ANTOINE_HIGH_C = 244.485D;

    public static final double ANTOINE_HIGH_CUTOFF_C = 100.0D;

    public static final double TRIPLE_POINT_KPA = 0.6113D;

    public static final double ZERO_CELSIUS = 273.15D;

    private WaterPhysics() {
    }

    public static double boilingPointCelsius(double pressureKPa) {
        double logPressure = Math.log10(Math.max(pressureKPa, TRIPLE_POINT_KPA) * MMHG_PER_KPA);
        double celsius = ANTOINE_LOW_B / (ANTOINE_LOW_A - logPressure) - ANTOINE_LOW_C;
        if (celsius > ANTOINE_HIGH_CUTOFF_C) {
            celsius = ANTOINE_HIGH_B / (ANTOINE_HIGH_A - logPressure) - ANTOINE_HIGH_C;
        }
        return celsius;
    }

    public static double boilingPointKelvin(double pressureKPa) {
        return Math.max(ZERO_CELSIUS, boilingPointCelsius(pressureKPa) + ZERO_CELSIUS);
    }

    public static double saturationPressureKPa(double kelvin) {
        double celsius = kelvin - ZERO_CELSIUS;
        double logMillimetres;
        if (celsius <= ANTOINE_HIGH_CUTOFF_C) {
            logMillimetres = ANTOINE_LOW_A - ANTOINE_LOW_B / (celsius + ANTOINE_LOW_C);
        } else {
            logMillimetres = ANTOINE_HIGH_A - ANTOINE_HIGH_B / (celsius + ANTOINE_HIGH_C);
        }
        return Math.pow(10.0D, logMillimetres) / MMHG_PER_KPA;
    }
}
