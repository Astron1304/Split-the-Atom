package net.multyfora.sta.radiation;

import java.util.Locale;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID, value = Dist.CLIENT)
public final class RadiationTooltips {

    private RadiationTooltips() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        float contamination = Contamination.get(stack);
        if (contamination > 0.0F) {
            event.getToolTip().add(1, Component.translatable("tooltip.sta.contamination",
                    String.format(Locale.ROOT, "%.2f", contamination)).withStyle(ChatFormatting.RED));
        }
        Irradiation irradiation = stack.get(Irradiation.COMPONENT.get());
        if (irradiation != null && event.getContext().level() != null) {
            double rate = irradiation.grayPerHour(event.getContext().level().getGameTime());
            if (rate > 1.0E-6D) {
                event.getToolTip().add(1, Component.translatable("tooltip.sta.irradiated",
                        RadiationFormat.rateComponent(rate)).withStyle(ChatFormatting.RED));
            }
        }
        if (stack.getItem() instanceof DosimeterItem) {
            double dose = DeviceComponents.dosimeterDose(stack);
            int tier = DosimeterItem.tier(dose);
            ChatFormatting style = tier == 0 ? ChatFormatting.GRAY
                    : tier == 1 ? ChatFormatting.YELLOW : tier == 2 ? ChatFormatting.GOLD : ChatFormatting.RED;
            event.getToolTip().add(1, Component.translatable("tooltip.sta.dosimeter.recorded",
                    RadiationFormat.dose(dose)).withStyle(style));
        }
    }
}
