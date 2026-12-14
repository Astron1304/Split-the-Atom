package net.multyfora.sta.display;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.multyfora.sta.instrument.Alarm;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class Readout {

    public static final int NONE = -1;
    public static final int RED = Alarm.Lamp.RED.color();
    public static final int AMBER = Alarm.Lamp.AMBER.color();
    public static final int GREEN = Alarm.Lamp.GREEN.color();
    public static final int GREY = 0x8A8A8A;

    private Readout() {
    }

    public static MutableComponent tint(MutableComponent text, int colour) {
        return colour == NONE ? text : text.withColor(colour);
    }

    public static int level(float fraction) {
        return fraction < 0.2F ? RED : fraction < 0.5F ? AMBER : GREEN;
    }

    public static int heat(float fraction) {
        return fraction >= 0.8F ? RED : fraction >= 0.5F ? AMBER : GREEN;
    }

    public static String percent(float fraction) {
        return Math.round(Math.max(0.0F, Math.min(1.0F, fraction)) * 100.0F) + "%";
    }

    public static String precise(float fraction) {
        return String.format(Locale.ROOT, "%.1f%%", Math.max(0.0F, Math.min(1.0F, fraction)) * 100.0F);
    }

    public static String duration(double ticks) {
        long seconds = Math.max(0L, Math.round(ticks / 20.0D));
        if (seconds < 60L) {
            return seconds + "s";
        }
        if (seconds < 3600L) {
            return seconds / 60L + "m " + String.format(Locale.ROOT, "%02ds", seconds % 60L);
        }
        long hours = seconds / 3600L;
        if (hours > 99L) {
            return "99h+";
        }
        return hours + "h " + String.format(Locale.ROOT, "%02dm", seconds % 3600L / 60L);
    }

    public static List<Component> options(String group, String... keys) {
        List<Component> out = new ArrayList<>(keys.length);
        for (String key : keys) {
            out.add(Component.translatable("sta.display_source." + group + "." + key));
        }
        return out;
    }

    public static <E extends Enum<E>> List<Component> options(String group, E[] values) {
        List<Component> out = new ArrayList<>(values.length);
        for (E value : values) {
            out.add(Component.translatable("sta.display_source." + group + "." + value.name().toLowerCase(Locale.ROOT)));
        }
        return out;
    }

    public static <E extends Enum<E>> E pick(E[] values, int index) {
        return values[Math.floorMod(index, values.length)];
    }
}
