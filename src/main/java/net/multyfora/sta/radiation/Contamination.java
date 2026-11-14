package net.multyfora.sta.radiation;

import com.mojang.serialization.Codec;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Contamination {

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SplittheAtom.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> AMOUNT =
            COMPONENTS.registerComponentType("contamination", builder -> builder
                    .persistent(Codec.FLOAT)
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    public static final double MINIMUM = 0.001D;

    private Contamination() {
    }

    public static float get(ItemStack stack) {
        return stack.isEmpty() ? 0.0F : stack.getOrDefault(AMOUNT.get(), 0.0F);
    }

    public static void set(ItemStack stack, double amount) {
        if (stack.isEmpty()) {
            return;
        }
        if (amount < MINIMUM) {
            stack.remove(AMOUNT.get());
        } else {
            stack.set(AMOUNT.get(), (float) amount);
        }
    }

    public static void add(ItemStack stack, double amount) {
        set(stack, get(stack) + amount);
    }

    public static void scale(ItemStack stack, double factor) {
        float current = get(stack);
        if (current > 0.0F) {
            set(stack, current * factor);
        }
    }

    public static boolean has(ItemStack stack) {
        return get(stack) > 0.0F;
    }
}
