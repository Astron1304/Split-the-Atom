package net.multyfora.sta.turbine;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

public interface TurbinePartBlock {

    DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    BooleanProperty ASSEMBLED = BooleanProperty.create("assembled");

    TurbinePart part();

    static Direction placementFlow(BlockPlaceContext context) {
        Direction flow = matchingFlow(context);
        return context.getPlayer() != null && context.getPlayer().isShiftKeyDown() ? flow.getOpposite() : flow;
    }

    private static Direction matchingFlow(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        BlockState against = context.getLevel().getBlockState(context.getClickedPos().relative(clicked.getOpposite()));
        if (clicked.getAxis().isHorizontal() && against.getBlock() instanceof TurbinePartBlock
                && against.getValue(FACING).getAxis() == clicked.getAxis()) {
            return against.getValue(FACING);
        }
        return context.getHorizontalDirection();
    }
}
