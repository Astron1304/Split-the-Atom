package net.multyfora.sta.turbine;

import net.minecraft.util.StringRepresentable;

public enum TurbineCasing implements StringRepresentable {
    NONE("none"),
    SMALL("small"),
    MEDIUM("medium"),
    BIG("big");

    private final String name;

    TurbineCasing(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
