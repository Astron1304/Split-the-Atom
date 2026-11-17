package net.multyfora.sta.radiation;

import com.mojang.serialization.Codec;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DeviceComponents {

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SplittheAtom.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> GEIGER_SCANNING =
            COMPONENTS.registerComponentType("geiger_scanning", builder -> builder
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> GEIGER_LEVEL =
            COMPONENTS.registerComponentType("geiger_level", builder -> builder
                    .persistent(Codec.FLOAT)
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> DOSIMETER_DOSE =
            COMPONENTS.registerComponentType("dosimeter_dose", builder -> builder
                    .persistent(Codec.DOUBLE)
                    .networkSynchronized(ByteBufCodecs.DOUBLE));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> DOSIMETER_BASELINE =
            COMPONENTS.registerComponentType("dosimeter_baseline", builder -> builder
                    .persistent(Codec.DOUBLE)
                    .networkSynchronized(ByteBufCodecs.DOUBLE));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WASTE_DRUM_FILL =
            COMPONENTS.registerComponentType("waste_drum_fill", builder -> builder
                    .persistent(Codec.intRange(1, Integer.MAX_VALUE))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    private DeviceComponents() {
    }

    public static boolean geigerScanning(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(GEIGER_SCANNING.get(), false);
    }

    public static void setGeigerScanning(ItemStack stack, boolean scanning) {
        if (stack.isEmpty()) {
            return;
        }
        if (scanning) {
            stack.set(GEIGER_SCANNING.get(), true);
        } else {
            stack.remove(GEIGER_SCANNING.get());
        }
    }

    public static float geigerLevel(ItemStack stack) {
        return stack.isEmpty() ? 0.0F : stack.getOrDefault(GEIGER_LEVEL.get(), 0.0F);
    }

    public static void setGeigerLevel(ItemStack stack, float level) {
        if (stack.isEmpty()) {
            return;
        }
        float current = geigerLevel(stack);
        if (Math.abs(current - level) > 0.001F) {
            stack.set(GEIGER_LEVEL.get(), level);
        }
    }

    public static double dosimeterDose(ItemStack stack) {
        return stack.isEmpty() ? 0.0D : stack.getOrDefault(DOSIMETER_DOSE.get(), 0.0D);
    }

    public static void setDosimeterDose(ItemStack stack, double dose) {
        if (stack.isEmpty()) {
            return;
        }
        if (dose <= 0.0D) {
            stack.remove(DOSIMETER_DOSE.get());
        } else {
            stack.set(DOSIMETER_DOSE.get(), dose);
        }
    }

    public static double dosimeterBaseline(ItemStack stack) {
        return stack.isEmpty() ? 0.0D : stack.getOrDefault(DOSIMETER_BASELINE.get(), 0.0D);
    }

    public static void setDosimeterBaseline(ItemStack stack, double baseline) {
        if (stack.isEmpty()) {
            return;
        }
        if (baseline <= 0.0D) {
            stack.remove(DOSIMETER_BASELINE.get());
        } else {
            stack.set(DOSIMETER_BASELINE.get(), baseline);
        }
    }
}
