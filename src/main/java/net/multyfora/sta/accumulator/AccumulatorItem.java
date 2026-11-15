package net.multyfora.sta.accumulator;

import com.simibubi.create.api.connectivity.ConnectivityHandler;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class AccumulatorItem extends BlockItem {

    public AccumulatorItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        if (result.consumesAction()) {
            placeLayer(context);
        }
        return result;
    }

    private void placeLayer(BlockPlaceContext context) {
        Player player = context.getPlayer();
        Direction face = context.getClickedFace();
        if (player == null || player.isShiftKeyDown() || !face.getAxis().isVertical()) {
            return;
        }
        ItemStack stack = context.getItemInHand();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockPos placedOn = pos.relative(face.getOpposite());
        if (!AccumulatorBlock.isAccumulator(level.getBlockState(placedOn))) {
            return;
        }
        AccumulatorBlockEntity part = ConnectivityHandler.partAt(SplittheAtom.ACCUMULATOR_ENTITY.get(), level,
                placedOn);
        AccumulatorBlockEntity head = part == null ? null : part.getControllerBE();
        if (head == null || head.getWidth() == 1) {
            return;
        }
        int width = head.getWidth();
        BlockPos start = face == Direction.DOWN ? head.getBlockPos().below()
                : head.getBlockPos().above(head.getHeight());
        if (start.getY() != pos.getY()) {
            return;
        }
        int needed = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockState there = level.getBlockState(start.offset(x, 0, z));
                if (AccumulatorBlock.isAccumulator(there)) {
                    continue;
                }
                if (!there.canBeReplaced()) {
                    return;
                }
                needed++;
            }
        }
        if (!player.isCreative() && stack.getCount() < needed) {
            return;
        }
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos at = start.offset(x, 0, z);
                if (!AccumulatorBlock.isAccumulator(level.getBlockState(at))) {
                    super.place(BlockPlaceContext.at(context, at, face));
                }
            }
        }
    }
}
