package net.multyfora.sta;

import java.util.List;
import java.util.Locale;

import net.createmod.catnip.lang.LangBuilder;
import net.multyfora.sta.heat.WaterPhysics;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public final class StaGoggles {

    private StaGoggles() {
    }

    public static LangBuilder lang() {
        return new LangBuilder(SplittheAtom.MODID);
    }

    public static void header(List<Component> tooltip, String key, Object... args) {
        lang().translate("goggles." + key, args).forGoggles(tooltip);
    }

    public static void stat(List<Component> tooltip, String labelKey, Component value) {
        lang().translate("goggles." + labelKey).style(ChatFormatting.GRAY).space().add(value.copy())
                .forGoggles(tooltip, 1);
    }

    public static void stat(List<Component> tooltip, String labelKey, ChatFormatting color, String valueKey,
            Object... args) {
        stat(tooltip, labelKey, Component.translatable("sta.goggles." + valueKey, args).withStyle(color));
    }

    public static void note(List<Component> tooltip, ChatFormatting color, String key, Object... args) {
        lang().translate("goggles." + key, args).style(color).forGoggles(tooltip, 1);
    }

    public static String celsius(double kelvin) {
        return String.format(Locale.ROOT, "%.0f°C", kelvin - WaterPhysics.ZERO_CELSIUS);
    }

    public static String whole(double value) {
        return String.format(Locale.ROOT, "%,.0f", value);
    }

    public static String number(double value) {
        return String.format(Locale.ROOT, "%,.1f", value);
    }

    public static String percent(double fraction) {
        return String.format(Locale.ROOT, "%.0f", fraction * 100.0D);
    }

    public static ChatFormatting pressureColor(double pressure, double rating) {
        double load = pressure / rating;
        return load >= 0.9D ? ChatFormatting.RED : load >= 0.7D ? ChatFormatting.GOLD : ChatFormatting.AQUA;
    }
}
