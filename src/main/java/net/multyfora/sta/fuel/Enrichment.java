package net.multyfora.sta.fuel;

import com.mojang.serialization.Codec;

import java.util.Locale;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.reactor.ReactorTuning;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Enrichment {

    public static final float NATURAL = 0.72F;

    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SplittheAtom.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> ENRICHMENT =
            DATA_COMPONENTS.registerComponentType("enrichment", builder -> builder
                    .persistent(Codec.FLOAT)
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PELLETS =
            DATA_COMPONENTS.registerComponentType("enrichment_pellets", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    private Enrichment() {
    }

    public static boolean has(ItemStack stack) {
        return stack.has(ENRICHMENT.get());
    }

    public static float get(ItemStack stack) {
        return stack.getOrDefault(ENRICHMENT.get(), NATURAL);
    }

    public static void set(ItemStack stack, float percent) {
        stack.set(ENRICHMENT.get(), Math.round(percent * 100.0F) / 100.0F);
    }

    public static int pellets(ItemStack stack) {
        return stack.getOrDefault(PELLETS.get(), 1);
    }

    public static void copy(ItemStack from, ItemStack to) {
        if (has(from) && !to.isEmpty()) {
            set(to, get(from));
            if (from.has(PELLETS.get())) {
                to.set(PELLETS.get(), from.get(PELLETS.get()));
            }
        }
    }

    public static void addPellet(ItemStack target, ItemStack pellet) {
        if (!has(pellet) || target.isEmpty()) {
            return;
        }
        int before = target.has(PELLETS.get()) ? target.get(PELLETS.get()) : 0;
        int added = pellets(pellet);
        float total = before * get(target) + added * get(pellet);
        set(target, total / (before + added));
        target.set(PELLETS.get(), before + added);
    }

    public static void average(Iterable<ItemStack> inputs, ItemStack result) {
        float total = 0.0F;
        int count = 0;
        for (ItemStack stack : inputs) {
            if (has(stack)) {
                total += pellets(stack) * get(stack);
                count += pellets(stack);
            }
        }
        if (count > 0 && !result.isEmpty()) {
            set(result, total / count);
            result.set(PELLETS.get(), count);
        }
    }

    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        boolean rod = stack.is(SplittheAtom.FUEL_ROD_ITEM.get());
        if (has(stack) || rod) {
            float percent = has(stack) ? get(stack) : ReactorTuning.REFERENCE_ENRICHMENT;
            event.getToolTip().add(1, Component.translatable("tooltip.sta.enrichment",
                    String.format(Locale.ROOT, "%.2f", percent)).withStyle(ChatFormatting.GREEN));
        }
        if (rod) {
            event.getToolTip().add(2, Burnup.tooltip(Burnup.get(stack)));
        }
    }
}
