package net.multyfora.sta.compat.simulated;

import dev.simulated_team.simulated.content.items.rope.RopeItem.RopeItem;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public class SteelCableItem extends RopeItem {

    private static int placing = SteelCableLinks.NONE;

    private final int kind;

    public SteelCableItem(Properties properties, int kind) {
        super(properties);
        this.kind = kind;
    }

    public static Item bare() {
        return new SteelCableItem(new Item.Properties(), SteelCableLinks.BARE);
    }

    public static Item insulated() {
        return new SteelCableItem(new Item.Properties(), SteelCableLinks.INSULATED);
    }

    public static int placing() {
        return placing;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide()) {
            return super.useOn(context);
        }
        placing = kind;
        try {
            return super.useOn(context);
        } finally {
            placing = SteelCableLinks.NONE;
        }
    }
}
