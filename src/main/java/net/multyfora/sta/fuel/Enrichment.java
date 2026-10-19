package net.multyfora.sta.fuel;

import com.mojang.serialization.Codec;

import java.util.Locale;

import net.multyfora.sta.SplittheAtom;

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

    public static void copy(ItemStack from, ItemStack to) {
        if (has(from) && !to.isEmpty()) {
            set(to, get(from));
        }
    }

    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (has(stack)) {
            event.getToolTip().add(1, Component.translatable("tooltip.sta.enrichment",
                    String.format(Locale.ROOT, "%.2f", get(stack))).withStyle(ChatFormatting.GREEN));
        }
    }
}
