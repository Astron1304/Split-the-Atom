package net.multyfora.sta.fuel;

import com.mojang.serialization.Codec;

import java.util.Locale;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Burnup {

    public static final long LIFE_TICKS = 30L * 24000L;
    public static final int SHADES = 32;
    private static final float DEPLETED_BRIGHTNESS = 0.18F;

    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SplittheAtom.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> COMPONENT =
            DATA_COMPONENTS.registerComponentType("burnup", builder -> builder
                    .persistent(Codec.floatRange(0.0F, 1.0F))
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    private Burnup() {
    }

    public static float get(ItemStack stack) {
        return stack.getOrDefault(COMPONENT.get(), 0.0F);
    }

    public static double fuelLeft(float burnup) {
        return Mth.clamp(1.0D - burnup, 0.0D, 1.0D);
    }

    public static int shade(float burnup) {
        return Mth.clamp((int) (burnup * SHADES), 0, SHADES);
    }

    public static int tint(float burnup) {
        float brightness = Mth.lerp(shade(burnup) / (float) SHADES, 1.0F, DEPLETED_BRIGHTNESS);
        int channel = Math.round(brightness * 255.0F);
        return FastColor.ARGB32.color(255, channel, channel, channel);
    }

    public static Component tooltip(float burnup) {
        return Component.translatable("tooltip.sta.burnup",
                String.format(Locale.ROOT, "%.1f", burnup * 100.0F)).withStyle(ChatFormatting.GRAY);
    }
}
