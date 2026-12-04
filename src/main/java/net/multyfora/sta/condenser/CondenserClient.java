package net.multyfora.sta.condenser;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.util.FastColor;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

public final class CondenserClient {

    private static final float LIFT = 0.1F;

    private CondenserClient() {
    }

    public static int paint(DyeColor color) {
        int dye = color.getTextureDiffuseColor();
        return FastColor.ARGB32.color(255, lift(FastColor.ARGB32.red(dye)), lift(FastColor.ARGB32.green(dye)),
                lift(FastColor.ARGB32.blue(dye)));
    }

    private static int lift(int channel) {
        return channel + (int) ((255 - channel) * LIFT);
    }

    public static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> paint(state.getValue(CondenserBlock.COLOR)),
                SplittheAtom.CONDENSER.get());
    }

    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> paint(CondenserBlock.DEFAULT_COLOR), SplittheAtom.CONDENSER_ITEM.get());
    }
}
