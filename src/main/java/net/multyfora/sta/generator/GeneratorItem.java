package net.multyfora.sta.generator;

import com.simibubi.create.api.connectivity.ConnectivityHandler;

import net.multyfora.sta.SplittheAtom;

import net.createmod.catnip.math.VecHelper;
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

public class GeneratorItem extends BlockItem {

    public GeneratorItem(Block block, Properties properties) {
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
        if (player == null || player.isShiftKeyDown()) {
            return;
        }
        Direction face = context.getClickedFace();
        ItemStack stack = context.getItemInHand();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockPos placedOn = pos.relative(face.getOpposite());
        Axis axis = GeneratorBlock.axisOf(level.getBlockState(placedOn));
        if (axis == null || face.getAxis() != axis) {
            return;
        }
        GeneratorBlockEntity part = ConnectivityHandler.partAt(SplittheAtom.ELECTRIC_GENERATOR_ENTITY.get(), level,
                placedOn);
        GeneratorBlockEntity controller = part == null ? null : part.getControllerBE();
        if (controller == null || controller.getWidth() == 1) {
            return;
        }
        int width = controller.getWidth();
        Direction along = Direction.fromAxisAndDirection(axis, AxisDirection.POSITIVE);
        BlockPos start = face == along.getOpposite() ? controller.getBlockPos().relative(along.getOpposite())
                : controller.getBlockPos().relative(along, controller.getHeight());
        if (VecHelper.getCoordinate(start, axis) != VecHelper.getCoordinate(pos, axis)) {
            return;
        }

        int needed = 0;
        for (int a = 0; a < width; a++) {
            for (int b = 0; b < width; b++) {
                BlockState there = level.getBlockState(cell(start, axis, a, b));
                if (GeneratorBlock.isGenerator(there)) {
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
                BlockPos at = cell(start, axis, a, b);
                if (!GeneratorBlock.isGenerator(level.getBlockState(at))) {
                    super.place(BlockPlaceContext.at(context, at, face));
                }
            }
        }
    }

    private static BlockPos cell(BlockPos start, Axis axis, int a, int b) {
        return axis == Axis.X ? start.offset(0, a, b) : start.offset(a, b, 0);
    }
}
