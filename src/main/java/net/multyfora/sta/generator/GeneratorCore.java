package net.multyfora.sta.generator;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;

public enum GeneratorCore implements StringRepresentable {
    NONE(0, 0.0D),
    SMALL(1, 0.85D),
    MEDIUM(3, 0.92D),
    LARGE(5, 0.97D);

    private final int width;
    private final double efficiency;

    GeneratorCore(int width, double efficiency) {
        this.width = width;
        this.efficiency = efficiency;
    }

    public int width() {
        return width;
    }

    public double efficiency() {
        return efficiency;
    }

    public static GeneratorCore ofWidth(int width) {
        return width >= 5 ? LARGE : width >= 3 ? MEDIUM : SMALL;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
