package net.multyfora.sta.tower;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CoolingTowerBasinBlock extends CoolingTowerBlock {

    public static final MapCodec<CoolingTowerBasinBlock> CODEC = simpleCodec(CoolingTowerBasinBlock::new);

    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    public static final BooleanProperty NORTH_WEST = BooleanProperty.create("north_west");
    public static final BooleanProperty NORTH_EAST = BooleanProperty.create("north_east");
    public static final BooleanProperty SOUTH_WEST = BooleanProperty.create("south_west");
    public static final BooleanProperty SOUTH_EAST = BooleanProperty.create("south_east");

    private static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 8.0D, 16.0D);

    public CoolingTowerBasinBlock(Properties properties) {
        super(properties);
        BlockState state = defaultBlockState().setValue(FILLED, false).setValue(NORTH_WEST, false)
                .setValue(NORTH_EAST, false).setValue(SOUTH_WEST, false).setValue(SOUTH_EAST, false);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(joined(direction), false);
        }
        registerDefaultState(state);
    }

    public static BooleanProperty joined(Direction direction) {
        return PipeBlock.PROPERTY_BY_DIRECTION.get(direction);
    }

    @Override
    public Part part() {
        return Part.BASIN;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH,
                BlockStateProperties.WEST, FILLED, NORTH_WEST, NORTH_EAST, SOUTH_WEST, SOUTH_EAST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(joined(direction),
                    context.getLevel().getBlockState(context.getClickedPos().relative(direction)).is(this));
        }
        return withCorners(state, context.getLevel(), context.getClickedPos());
    }

    private BlockState withCorners(BlockState state, BlockGetter level, BlockPos pos) {
        return state.setValue(NORTH_WEST, corner(state, level, pos, Direction.NORTH, Direction.WEST))
                .setValue(NORTH_EAST, corner(state, level, pos, Direction.NORTH, Direction.EAST))
                .setValue(SOUTH_WEST, corner(state, level, pos, Direction.SOUTH, Direction.WEST))
                .setValue(SOUTH_EAST, corner(state, level, pos, Direction.SOUTH, Direction.EAST));
    }

    private boolean corner(BlockState state, BlockGetter level, BlockPos pos, Direction first, Direction second) {
        return state.getValue(joined(first)) && state.getValue(joined(second))
                && !level.getBlockState(pos.relative(first).relative(second)).is(this);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        return direction.getAxis().isHorizontal()
                ? withCorners(state.setValue(joined(direction), neighbourState.is(this)), level, pos)
                : state;
    }

    @Override
    protected void updateIndirectNeighbourShapes(BlockState state, LevelAccessor level, BlockPos pos, int flags,
            int recursionLeft) {
        for (Direction first : new Direction[] { Direction.NORTH, Direction.SOUTH }) {
            for (Direction second : new Direction[] { Direction.WEST, Direction.EAST }) {
                BlockPos diagonal = pos.relative(first).relative(second);
                BlockState basin = level.getBlockState(diagonal);
                if (basin.is(this)) {
                    BlockState refreshed = withCorners(basin, level, diagonal);
                    if (refreshed != basin) {
                        level.setBlock(diagonal, refreshed, flags, recursionLeft);
                    }
                }
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
