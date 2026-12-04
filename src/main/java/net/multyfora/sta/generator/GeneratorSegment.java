package net.multyfora.sta.generator;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;

public enum GeneratorSegment implements StringRepresentable {
    SINGLE,
    FRONT,
    MIDDLE,
    BACK;

    public static GeneratorSegment of(int along, int length) {
        if (length <= 1) {
            return SINGLE;
        }
        return along <= 0 ? FRONT : along >= length - 1 ? BACK : MIDDLE;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
