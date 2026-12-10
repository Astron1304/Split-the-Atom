package net.multyfora.sta.turbine;

public enum TurbinePart {
    STEAM_CHEST(0),
    HP_VANES(2),
    HP_ROTOR(2),
    LP_VANES(3),
    LP_ROTOR(3),
    EXHAUST_HOOD(0);

    private final int bladeRadius;

    TurbinePart(int bladeRadius) {
        this.bladeRadius = bladeRadius;
    }

    public boolean blading() {
        return bladeRadius > 0;
    }

    public boolean rotor() {
        return this == HP_ROTOR || this == LP_ROTOR;
    }

    public boolean vanes() {
        return this == HP_VANES || this == LP_VANES;
    }

    public boolean highPressure() {
        return this == HP_VANES || this == HP_ROTOR;
    }

    public int bladeRadius() {
        return bladeRadius;
    }

    public TurbinePart vanesFor() {
        return this == HP_ROTOR ? HP_VANES : LP_VANES;
    }

    public static boolean inCasing(int radius, int across, int up) {
        if (across == 0 && up == 0) {
            return false;
        }
        return Math.abs(across) <= radius && Math.abs(up) <= radius;
    }

    public static boolean corner(int radius, int across, int up) {
        return inCasing(radius, across, up) && across * across + up * up > radius * radius + radius;
    }
}
