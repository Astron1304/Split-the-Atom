package net.multyfora.sta.heat;

public final class TankHeat {

    private TankHeat() {
    }

    public static double capacity(double liquidAmount, double steamAmount, double liquidSpecificHeat,
            double steamSpecificHeat) {
        return liquidAmount * liquidSpecificHeat + steamAmount * steamSpecificHeat;
    }

    public static double mix(double currentKelvin, double currentCapacity, double addedCapacity,
            double addedKelvin) {
        double total = currentCapacity + addedCapacity;
        if (total <= 0.0D) {
            return currentKelvin;
        }
        return (currentKelvin * currentCapacity + addedKelvin * addedCapacity) / total;
    }

    public static int affordableVaporisation(double kelvin, double heatCapacity, double latentHeat,
            double floorKelvin) {
        if (heatCapacity <= 0.0D || latentHeat <= 0.0D || kelvin <= floorKelvin) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, heatCapacity * (kelvin - floorKelvin) / latentHeat);
    }

    public static double spendLatent(double kelvin, double heatCapacity, int vaporised, double latentHeat,
            double floorKelvin) {
        if (heatCapacity <= 0.0D) {
            return kelvin;
        }
        return Math.max(floorKelvin, kelvin - (vaporised * latentHeat) / heatCapacity);
    }
}
