package net.multyfora.sta.radiation;

import java.util.Locale;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class RadiationFormat {

    private RadiationFormat() {
    }

    public static String rate(double grayPerHour) {
        double abs = Math.abs(grayPerHour);
        if (abs < 5.0E-7D) {
            return "0 µGy/h";
        }
        if (abs < 1.0E-3D) {
            return String.format(Locale.ROOT, "%.1f µGy/h", grayPerHour * 1.0E6D);
        }
        if (abs < 1.0D) {
            return String.format(Locale.ROOT, "%.1f mGy/h", grayPerHour * 1.0E3D);
        }
        return String.format(Locale.ROOT, "%.2f Gy/h", grayPerHour);
    }

    public static String dose(double gray) {
        double abs = Math.abs(gray);
        if (abs < 5.0E-4D) {
            return "0 mGy";
        }
        if (abs < 1.0D) {
            return String.format(Locale.ROOT, "%.0f mGy", gray * 1.0E3D);
        }
        return String.format(Locale.ROOT, "%.2f Gy", gray);
    }

    public static String amount(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    public static ChatFormatting colour(double grayPerHour) {
        if (grayPerHour < 5.0E-5D) {
            return ChatFormatting.GREEN;
        }
        if (grayPerHour < 2.0E-3D) {
            return ChatFormatting.YELLOW;
        }
        if (grayPerHour < 5.0E-2D) {
            return ChatFormatting.GOLD;
        }
        if (grayPerHour < 1.0D) {
            return ChatFormatting.RED;
        }
        return ChatFormatting.DARK_RED;
    }

    public static MutableComponent rateComponent(double grayPerHour) {
        return Component.literal(rate(grayPerHour)).withStyle(colour(grayPerHour));
    }
}
