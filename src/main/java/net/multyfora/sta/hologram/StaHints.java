package net.multyfora.sta.hologram;

import com.simibubi.create.content.equipment.goggles.GogglesItem;

import net.multyfora.ruminate.Ruminate;
import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.condenser.CondenserBlockEntity;
import net.multyfora.sta.turbine.TurbineRotorBlockEntity;
import net.multyfora.sta.turbine.TurbineSteamChestBlockEntity;

import net.minecraft.resources.ResourceLocation;

public final class StaHints {

    private static final int MACHINE_REACH = 20;

    private StaHints() {
    }

    public static void register() {
        Ruminate.register(id("turbine"), TurbineSteamChestBlockEntity.class, HologramSources::turbine)
                .visibleWhen(GogglesItem::isWearingGoggles)
                .reach(MACHINE_REACH);
        Ruminate.register(id("condenser"), CondenserBlockEntity.class, HologramSources::condenser)
                .visibleWhen(GogglesItem::isWearingGoggles)
                .reach(MACHINE_REACH);
        Ruminate.register(id("blading"), TurbineRotorBlockEntity.class, HologramBlading::line)
                .visibleWhen(GogglesItem::isWearingGoggles)
                .reach(MACHINE_REACH);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, path);
    }
}
