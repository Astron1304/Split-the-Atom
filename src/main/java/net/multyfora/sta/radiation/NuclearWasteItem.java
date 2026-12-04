package net.multyfora.sta.radiation;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class NuclearWasteItem extends DispersibleItem {

    public NuclearWasteItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return Integer.MAX_VALUE;
    }
}
