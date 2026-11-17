package net.multyfora.sta.radiation;

import java.util.List;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaGoggles;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public class WasteDrumItem extends BlockItem {

    public WasteDrumItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static int contents(ItemStack stack) {
        return stack.isEmpty() ? 0 : stack.getOrDefault(DeviceComponents.WASTE_DRUM_FILL.get(), 0);
    }

    @Override
    public void onDestroyed(ItemEntity entity, DamageSource source) {
        ItemStack stack = entity.getItem();
        int waste = contents(stack) * stack.getCount();
        if (waste > 0 && entity.level() instanceof ServerLevel level) {
            RadiationSpills.rupture(level, entity.position(), new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), waste));
        }
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return contents(stack) > 0 ? Integer.MAX_VALUE : super.getEntityLifespan(stack, level);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int waste = contents(stack);
        tooltip.add(waste == 0
                ? Component.translatable("item.sta.nuclear_waste_drum.empty").withStyle(ChatFormatting.GRAY)
                : Component.translatable("item.sta.nuclear_waste_drum.contents", StaGoggles.whole(waste),
                        StaGoggles.whole(WasteDrumBlockEntity.CAPACITY)).withStyle(ChatFormatting.GRAY));
    }
}
