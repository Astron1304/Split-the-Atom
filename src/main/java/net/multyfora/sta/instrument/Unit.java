package net.multyfora.sta.instrument;

import java.util.Locale;

public enum Unit {
    CELSIUS,
    KPA,
    PERCENT,
    MB_PER_TICK,
    MB,
    SU,
    RPM,
    FE_PER_TICK,
    FE,
    SECONDS,
    CELSIUS_PER_SECOND,
    COUNT,
    CENTS,
    GRAY_PER_HOUR;

    public String format(float value) {
        return switch (this) {
            case CELSIUS -> String.format(Locale.ROOT, "%.0f°C", value);
            case KPA -> pressure(value);
            case PERCENT -> String.format(Locale.ROOT, "%.0f%%", value);
            case MB_PER_TICK -> scaled(value, " mB/t");
            case MB -> scaled(value, " mB");
            case SU -> scaled(value, " SU");
            case RPM -> String.format(Locale.ROOT, "%.0f RPM", value);
            case FE_PER_TICK -> scaled(value, " FE/t");
            case FE -> scaled(value, " FE");
            case SECONDS -> String.format(Locale.ROOT, "%.0f s", value);
            case CELSIUS_PER_SECOND -> String.format(Locale.ROOT, "%.1f°C/s", value);
            case COUNT -> String.format(Locale.ROOT, "%.0f", value);
            case CENTS -> String.format(Locale.ROOT, "%.0f¢", value);
            case GRAY_PER_HOUR -> dose(value);
        };
    }

    public String scale(float value) {
        return switch (this) {
            case KPA -> value >= 1000.0F ? trim(value / 1000.0F) + "M" : trim(value);
            case SU, FE, FE_PER_TICK, MB, MB_PER_TICK -> Math.abs(value) >= 1.0E6F ? trim(value / 1.0E6F) + "M"
                    : Math.abs(value) >= 1000.0F ? trim(value / 1000.0F) + "k" : trim(value);
            default -> trim(value);
        };
    }

    public String symbol() {
        return switch (this) {
            case CELSIUS -> "°C";
            case KPA -> "kPa";
            case PERCENT -> "%";
            case MB_PER_TICK -> "mB/t";
            case MB -> "mB";
            case SU -> "SU";
            case RPM -> "RPM";
            case FE_PER_TICK -> "FE/t";
            case FE -> "FE";
            case SECONDS -> "s";
            case CELSIUS_PER_SECOND -> "°C/s";
            case COUNT -> "";
            case CENTS -> "¢";
            case GRAY_PER_HOUR -> "Gy/h";
        };
    }

    private static String dose(float grayPerHour) {
        if (grayPerHour >= 1.0F) {
            return String.format(Locale.ROOT, "%.1f Gy/h", grayPerHour);
        }
        if (grayPerHour >= 1.0E-3F) {
            return String.format(Locale.ROOT, "%.1f mGy/h", grayPerHour * 1000.0F);
        }
        return String.format(Locale.ROOT, "%.1f µGy/h", grayPerHour * 1.0E6F);
    }

    private static String pressure(float kPa) {
        if (kPa >= 10000.0F) {
            return String.format(Locale.ROOT, "%.1f MPa", kPa / 1000.0F);
        }
        if (kPa >= 1000.0F) {
            return String.format(Locale.ROOT, "%.2f MPa", kPa / 1000.0F);
        }
        if (kPa < 100.0F) {
            return String.format(Locale.ROOT, "%.1f kPa", kPa);
        }
        return String.format(Locale.ROOT, "%.0f kPa", kPa);
    }

    private static String scaled(float value, String suffix) {
        float magnitude = Math.abs(value);
        if (magnitude >= 1.0E6F) {
            return String.format(Locale.ROOT, "%.2fM%s", value / 1.0E6F, suffix);
        }
        if (magnitude >= 1.0E4F) {
            return String.format(Locale.ROOT, "%.1fk%s", value / 1000.0F, suffix);
        }
        if (magnitude < 10.0F && magnitude != Math.round(magnitude)) {
            return String.format(Locale.ROOT, "%.1f%s", value, suffix);
        }
        return String.format(Locale.ROOT, "%,.0f%s", value, suffix);
    }

    private static String trim(float value) {
        if (Math.abs(value - Math.round(value)) < 0.05F) {
            return Integer.toString(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
