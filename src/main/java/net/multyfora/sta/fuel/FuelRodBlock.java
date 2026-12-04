package net.multyfora.sta.fuel;

import com.mojang.serialization.MapCodec;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.reactor.MeltdownTuning;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FuelRodBlock extends BaseEntityBlock {

    public static final MapCodec<FuelRodBlock> CODEC = simpleCodec(FuelRodBlock::new);
    public static final EnumProperty<FuelRodPart> PART = EnumProperty.create("part", FuelRodPart.class);

    private static final VoxelShape BOTTOM_CAP = box(2, 0, 2, 14, 3, 14);
    private static final VoxelShape TOP_CAP = box(2, 13, 2, 14, 16, 14);
    private static final VoxelShape SINGLE_SHAPE = Shapes.or(BOTTOM_CAP, box(3, 3, 3, 13, 13, 13), TOP_CAP);
    private static final VoxelShape BOTTOM_SHAPE = Shapes.or(BOTTOM_CAP, box(3, 3, 3, 13, 16, 13));
    private static final VoxelShape MIDDLE_SHAPE = box(3, 0, 3, 13, 16, 13);
    private static final VoxelShape TOP_SHAPE = Shapes.or(box(3, 0, 3, 13, 13, 13), TOP_CAP);

    public FuelRodBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, FuelRodPart.SINGLE));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        BlockState connected = connect(state, level, pos);
        if (connected != state) {
            level.setBlock(pos, connected, UPDATE_CLIENTS);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction.getAxis() == Direction.Axis.Y ? connect(state, level, pos) : state;
    }

    private BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        return state.setValue(PART, FuelRodPart.of(level.getBlockState(pos.below()).is(this),
                level.getBlockState(pos.above()).is(this)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(PART)) {
            case SINGLE -> SINGLE_SHAPE;
            case BOTTOM -> BOTTOM_SHAPE;
            case MIDDLE -> MIDDLE_SHAPE;
            case TOP -> TOP_SHAPE;
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FuelRodBlockEntity(pos, state);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof FuelRodBlockEntity rod
                && rod.thermal().fuelK() > MeltdownTuning.HOT_TO_MINE_K) {
            return 0.0F;
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, SplittheAtom.FUEL_ROD_ENTITY.get(),
                (tickLevel, pos, tickState, rod) -> rod.tickLoose((ServerLevel) tickLevel));
    }
}
