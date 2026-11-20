package net.multyfora.sta.accumulator;

import com.simibubi.create.api.connectivity.ConnectivityHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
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
        if (player == null || player.isShiftKeyDown() || !(getBlock() instanceof AccumulatorBlock block)) {
            return;
        }
        ItemStack stack = context.getItemInHand();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockPos placedOn = pos.relative(face.getOpposite());
        BlockState placedOnState = level.getBlockState(placedOn);
        if (placedOnState.getBlock() != block || face.getAxis() != block.axis(placedOnState)) {
            return;
        }
        AccumulatorBlockEntity part = ConnectivityHandler.partAt(block.getBlockEntityType(), level, placedOn);
        AccumulatorBlockEntity head = part == null ? null : part.getControllerBE();
        if (head == null || head.getWidth() == 1) {
            return;
        }
        int width = head.getWidth();
        Axis axis = face.getAxis();
        Direction forward = Direction.fromAxisAndDirection(axis, AxisDirection.POSITIVE);
        BlockPos start = face == forward.getOpposite() ? head.getBlockPos().relative(forward.getOpposite())
                : head.getBlockPos().relative(forward, head.getHeight());
        if (start.get(axis) != pos.get(axis)) {
            return;
        }
        int needed = 0;
        for (int a = 0; a < width; a++) {
            for (int b = 0; b < width; b++) {
                BlockState there = level.getBlockState(across(start, axis, a, b));
                if (there.getBlock() == block) {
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
        for (int a = 0; a < width; a++) {
            for (int b = 0; b < width; b++) {
                BlockPos at = across(start, axis, a, b);
                if (level.getBlockState(at).getBlock() != block) {
                    super.place(BlockPlaceContext.at(context, at, face));
                }
            }
        }
    }

    private static BlockPos across(BlockPos start, Axis axis, int a, int b) {
        return switch (axis) {
            case X -> start.offset(0, a, b);
            case Y -> start.offset(a, 0, b);
            case Z -> start.offset(a, b, 0);
        };
    }
}
