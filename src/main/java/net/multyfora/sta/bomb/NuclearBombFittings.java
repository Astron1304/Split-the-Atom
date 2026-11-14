package net.multyfora.sta.bomb;

final class NuclearBombFittings {

    private NuclearBombFittings() {
    }

    static float[][] gauges(NuclearBombTier tier) {
        return switch (tier) {
            case SMALL -> new float[0][];
            case MEDIUM -> new float[][] {{-12.500F, 17.500F, -7.050F}};
            case LARGE -> new float[][] {{-36.000F, 25.000F, -8.050F}};
            default -> new float[0][];
            };
    }

    static float[][] lamps(NuclearBombTier tier) {
        return switch (tier) {
            case SMALL -> new float[][] {{-3.050F, 5.000F, -2.050F, 1.050F, 7.000F, 2.050F}, {-2.050F, 7.000F, -1.050F, 0.050F, 8.050F, 1.050F}};
            case MEDIUM -> new float[][] {{-4.050F, 19.000F, -8.050F, -1.950F, 21.000F, -7.000F}, {5.950F, 13.000F, -2.050F, 10.050F, 15.000F, 2.050F}, {6.950F, 15.000F, -1.050F, 9.050F, 16.050F, 1.050F}, {-24.050F, 17.950F, -0.050F, -22.950F, 21.050F, 1.050F}};
            case LARGE -> new float[][] {{-26.050F, 24.000F, -9.050F, -23.950F, 26.000F, -8.000F}, {-41.050F, 36.000F, -2.050F, -36.950F, 38.000F, 2.050F}, {-40.050F, 38.000F, -1.050F, -37.950F, 39.050F, 1.050F}, {-31.050F, 36.000F, -2.050F, -26.950F, 38.000F, 2.050F}, {-30.050F, 38.000F, -1.050F, -27.950F, 39.050F, 1.050F}, {-44.050F, 35.950F, 3.950F, -42.950F, 39.050F, 5.050F}};
            default -> new float[0][];
            };
    }

    static float[][] arms(NuclearBombTier tier) {
        return switch (tier) {
            case SMALL -> new float[0][];
            case MEDIUM -> new float[][] {{-25.000F, 19.000F, -0.050F, -22.000F, 20.000F, 1.050F}, {-24.050F, 19.000F, -1.000F, -22.950F, 20.000F, 2.000F}};
            case LARGE -> new float[][] {{-45.000F, 37.000F, 3.950F, -42.000F, 38.000F, 5.050F}, {-44.050F, 37.000F, 3.000F, -42.950F, 38.000F, 6.000F}};
            default -> new float[0][];
            };
    }

    static float[][] windows(NuclearBombTier tier) {
        return switch (tier) {
            case SMALL -> new float[][] {{-3.000F, -3.000F, -5.550F, 0.000F, -1.000F, -5.550F}, {-3.000F, -3.000F, 5.550F, 0.000F, -1.000F, 5.550F}};
            case MEDIUM -> new float[][] {{-4.000F, -11.000F, -18.050F, 5.000F, -1.000F, -18.050F}, {-4.000F, -11.000F, 18.050F, 5.000F, -1.000F, 18.050F}};
            case LARGE -> new float[][] {{-7.000F, -15.000F, -26.050F, 15.000F, -1.000F, -26.050F}, {-7.000F, -15.000F, 26.050F, 15.000F, -1.000F, 26.050F}, {-2.000F, 21.000F, -6.550F, 10.000F, 23.000F, -6.550F}, {-2.000F, 21.000F, 6.550F, 10.000F, 23.000F, 6.550F}, {-2.000F, 28.550F, -1.000F, 10.000F, 28.550F, 1.000F}};
            default -> new float[0][];
            };
    }
}
