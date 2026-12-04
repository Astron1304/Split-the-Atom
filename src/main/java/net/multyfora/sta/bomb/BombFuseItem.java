package net.multyfora.sta.bomb;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class BombFuseItem extends Item {

    private final BombFuse fuse;

    public BombFuseItem(BombFuse fuse, Properties properties) {
        super(properties);
        this.fuse = fuse;
    }

    public BombFuse fuse() {
        return fuse;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos master = NuclearBombBlockEntity.masterOf(level, context.getClickedPos());
        if (master == null || !(level.getBlockEntity(master) instanceof NuclearBombBlockEntity bomb)) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (bomb.fuseType().present()) {
            if (player != null && !level.isClientSide) {
                player.displayClientMessage(Component.translatable("sta.nuclear_bomb.fuse_taken")
                        .withStyle(ChatFormatting.GOLD), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            bomb.fit(fuse);
            level.playSound(null, master, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.8F);
            if (player == null || !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.sta." + fuse.getSerializedName() + "_fuse")
                .withStyle(ChatFormatting.GRAY));
    }
}
