package net.multyfora.sta;

import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;

import net.createmod.catnip.lang.FontHelper;
import net.minecraft.world.item.Item;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

public final class StaTooltips {

    private StaTooltips() {
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            describe(SplittheAtom.TURBINE_HP_VANES_ITEM.get());
            describe(SplittheAtom.TURBINE_HP_STAGE_ITEM.get());
            describe(SplittheAtom.TURBINE_LP_VANES_ITEM.get());
            describe(SplittheAtom.TURBINE_LP_STAGE_ITEM.get());
            describe(SplittheAtom.PRESSURISER_ITEM.get());
        });
    }

    private static void describe(Item item) {
        TooltipModifier.REGISTRY.register(item, new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE));
    }
}
