package net.multyfora.sta.tower;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.client.renderer.BiomeColors;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

public final class CoolingTowerClient {

    private static final int DEFAULT_WATER = 0x3F76E4;

    private CoolingTowerClient() {
    }

    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> level != null && pos != null
                ? BiomeColors.getAverageWaterColor(level, pos) : DEFAULT_WATER,
                SplittheAtom.COOLING_TOWER_BASIN.get());
    }
}
