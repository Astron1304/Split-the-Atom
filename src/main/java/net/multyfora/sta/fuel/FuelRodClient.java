package net.multyfora.sta.fuel;

import net.multyfora.sta.SplittheAtom;

import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

public final class FuelRodClient {

    private FuelRodClient() {
    }

    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> level != null && pos != null
                && level.getBlockEntity(pos) instanceof FuelRodBlockEntity rod ? Burnup.tint(rod.getBurnup()) : -1,
                SplittheAtom.FUEL_ROD.get());
    }

    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> Burnup.tint(Burnup.get(stack)), SplittheAtom.FUEL_ROD_ITEM.get());
    }
}
