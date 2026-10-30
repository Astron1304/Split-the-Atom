package net.multyfora.sta.fuel;

import net.minecraft.util.StringRepresentable;

public enum FuelRodPart implements StringRepresentable {
    SINGLE("single"),
    BOTTOM("bottom"),
    MIDDLE("middle"),
    TOP("top");

    private final String name;

    FuelRodPart(String name) {
        this.name = name;
    }

    public static FuelRodPart of(boolean rodBelow, boolean rodAbove) {
        if (rodBelow) {
            return rodAbove ? MIDDLE : TOP;
        }
        return rodAbove ? BOTTOM : SINGLE;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
