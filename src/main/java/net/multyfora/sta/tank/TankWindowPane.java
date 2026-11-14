package net.multyfora.sta.tank;

import net.minecraft.util.StringRepresentable;

public enum TankWindowPane implements StringRepresentable {
    NONE("none"),
    LOW("low"),
    HIGH("high"),
    SPAN("span");

    private final String name;

    TankWindowPane(String name) {
        this.name = name;
    }

    public static TankWindowPane of(int offset, int start, int end) {
        if (offset == start) {
            return LOW;
        }
        return offset == end ? HIGH : SPAN;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
