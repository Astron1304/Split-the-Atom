package net.multyfora.sta.bomb;

import java.util.List;

import javax.annotation.Nullable;

import net.multyfora.sta.fuel.Enrichment;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

public class NuclearBombItem extends BlockItem {

    private final NuclearBombTier tier;

    public NuclearBombItem(NuclearBombFootprintBlock block, Properties properties) {
        super(block, properties);
        this.tier = block.tier();
    }

    @Nullable
    private BlockPos standUnder(BlockPlaceContext context) {
        if (tier.isStand()) {
            return null;
        }
        Level level = context.getLevel();
        BlockPos hit = context.replacingClickedOnBlock() ? context.getClickedPos()
                : context.getClickedPos().relative(context.getClickedFace().getOpposite());
        BlockState state = level.getBlockState(hit);
        if (state.getBlock() instanceof NuclearBombPartBlock
                && state.getValue(NuclearBombPartBlock.TIER) == tier.stand()) {
            hit = NuclearBombPartBlock.master(state, hit);
            state = level.getBlockState(hit);
        }
        return state.getBlock() instanceof NuclearBombStandBlock stand && stand.tier() == tier.stand() ? hit : null;
    }

    private BlockPos masterSpot(BlockPlaceContext context) {
        BlockPos stand = standUnder(context);
        return stand != null ? stand.above(tier.liftOnStand())
                : tier.masterForPlacement(context.getClickedPos(), context.getHorizontalDirection());
    }

    private Direction facingAt(BlockPlaceContext context, BlockPos master) {
        BlockState below = context.getLevel().getBlockState(master.below(tier.liftOnStand()));
        return !tier.isStand() && below.getBlock() instanceof NuclearBombStandBlock stand && stand.tier() == tier.stand()
                ? below.getValue(HorizontalDirectionalBlock.FACING)
                : context.getHorizontalDirection().getOpposite();
    }

    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        return BlockPlaceContext.at(context, masterSpot(context), context.getClickedFace());
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        BlockPos master = masterSpot(context);
        if (!tier.fits(context.getLevel(), master, facingAt(context, master))) {
            Player player = context.getPlayer();
            if (player != null && !context.getLevel().isClientSide) {
                player.displayClientMessage(Component.translatable("sta.nuclear_bomb.no_room", tier.length(),
                        tier.height(), tier.width()).withStyle(ChatFormatting.GOLD), true);
            }
            return InteractionResult.FAIL;
        }
        return super.place(context);
    }

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = super.getPlacementState(context);
        return state == null ? null
                : state.setValue(HorizontalDirectionalBlock.FACING, facingAt(context, context.getClickedPos()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        if (!tier.isStand()) {
            tooltip.add(Component.translatable("tooltip.sta.nuclear_bomb.yield",
                    Math.round(tier.power(stack.get(Enrichment.ENRICHMENT.get()))))
                    .withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(Component.translatable("tooltip.sta.nuclear_bomb.size", tier.length(), tier.height(), tier.width())
                .withStyle(ChatFormatting.GRAY));
        if (!tier.isStand()) {
            tooltip.add(Component.translatable("tooltip.sta.nuclear_bomb.needs_fuse").withStyle(ChatFormatting.RED));
            tooltip.add(Component.translatable("tooltip.sta.nuclear_bomb.customise").withStyle(ChatFormatting.GRAY));
        }
    }
}
