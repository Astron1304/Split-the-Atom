package net.multyfora.sta.accumulator;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class AccumulatorBlock extends Block implements IBE<AccumulatorBlockEntity>, IWrenchable {

    public static final IntegerProperty WIDTH = IntegerProperty.create("width", 1, AccumulatorTuning.MAX_WIDTH);
    public static final IntegerProperty X = IntegerProperty.create("x", 0, AccumulatorTuning.MAX_WIDTH - 1);
    public static final IntegerProperty Z = IntegerProperty.create("z", 0, AccumulatorTuning.MAX_WIDTH - 1);
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final BooleanProperty BOTTOM = BooleanProperty.create("bottom");
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, AccumulatorTuning.CHARGE_STEPS);

    public AccumulatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(initialState(defaultBlockState()));
    }

    protected BlockState initialState(BlockState state) {
        return state.setValue(WIDTH, 1).setValue(X, 0).setValue(Z, 0)
                .setValue(TOP, true).setValue(BOTTOM, true).setValue(CHARGE, 0);
    }

    public Axis axis(BlockState state) {
        return Axis.Y;
    }

    public BlockState shaped(BlockState state, BlockPos offset, int width, int length) {
        return state
                .setValue(WIDTH, Mth.clamp(width, 1, AccumulatorTuning.MAX_WIDTH))
                .setValue(X, Mth.clamp(offset.getX(), 0, AccumulatorTuning.MAX_WIDTH - 1))
                .setValue(Z, Mth.clamp(offset.getZ(), 0, AccumulatorTuning.MAX_WIDTH - 1))
                .setValue(BOTTOM, offset.getY() == 0)
                .setValue(TOP, offset.getY() == length - 1);
    }

    public static boolean isAccumulator(BlockState state) {
        return state.getBlock() instanceof AccumulatorBlock;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WIDTH, X, Z, TOP, BOTTOM, CHARGE);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (oldState.getBlock() == state.getBlock() || moved) {
            return;
        }
        withBlockEntityDo(level, pos, AccumulatorBlockEntity::queueConnectivityUpdate);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (state.getBlock() == newState.getBlock()) {
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof AccumulatorBlockEntity accumulator) {
            accumulator.shareOut();
        }
        IBE.onRemove(state, level, pos, newState);
        if (be instanceof AccumulatorBlockEntity accumulator) {
            ConnectivityHandler.splitMulti(accumulator);
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(AccumulatorBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return false;
    }

    @Override
    public Class<AccumulatorBlockEntity> getBlockEntityClass() {
        return AccumulatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AccumulatorBlockEntity> getBlockEntityType() {
        return SplittheAtom.ACCUMULATOR_ENTITY.get();
    }
}
