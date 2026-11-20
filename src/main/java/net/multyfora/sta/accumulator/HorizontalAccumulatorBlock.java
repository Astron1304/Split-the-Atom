package net.multyfora.sta.accumulator;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class HorizontalAccumulatorBlock extends AccumulatorBlock {

    public static final EnumProperty<Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final IntegerProperty COLUMN = IntegerProperty.create("column", 0, AccumulatorTuning.MAX_WIDTH - 1);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, AccumulatorTuning.MAX_WIDTH - 1);
    public static final BooleanProperty FRONT = BooleanProperty.create("front");
    public static final BooleanProperty BACK = BooleanProperty.create("back");

    public HorizontalAccumulatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected BlockState initialState(BlockState state) {
        return state.setValue(AXIS, Axis.X).setValue(WIDTH, 1).setValue(COLUMN, 0).setValue(ROW, 0)
                .setValue(FRONT, true).setValue(BACK, true).setValue(CHARGE, 0);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, WIDTH, COLUMN, ROW, FRONT, BACK, CHARGE);
    }

    @Override
    public Axis axis(BlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    public BlockState shaped(BlockState state, BlockPos offset, int width, int length) {
        Axis axis = state.getValue(AXIS);
        int along = axis == Axis.X ? offset.getX() : offset.getZ();
        int column = axis == Axis.X ? offset.getZ() : width - 1 - offset.getX();
        return state
                .setValue(WIDTH, Mth.clamp(width, 1, AccumulatorTuning.MAX_WIDTH))
                .setValue(COLUMN, Mth.clamp(column, 0, AccumulatorTuning.MAX_WIDTH - 1))
                .setValue(ROW, Mth.clamp(offset.getY(), 0, AccumulatorTuning.MAX_WIDTH - 1))
                .setValue(FRONT, along == 0)
                .setValue(BACK, along == length - 1);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getPlayer() == null || !context.getPlayer().isShiftKeyDown()) {
            BlockState placedOn = context.getLevel()
                    .getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite()));
            if (placedOn.getBlock() == this) {
                return defaultBlockState().setValue(AXIS, placedOn.getValue(AXIS));
            }
        }
        return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction turned = rotation.rotate(Direction.fromAxisAndDirection(state.getValue(AXIS), AxisDirection.POSITIVE));
        return state.setValue(AXIS, turned.getAxis());
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state;
    }

    @Override
    public BlockEntityType<? extends AccumulatorBlockEntity> getBlockEntityType() {
        return SplittheAtom.HORIZONTAL_ACCUMULATOR_ENTITY.get();
    }
}
