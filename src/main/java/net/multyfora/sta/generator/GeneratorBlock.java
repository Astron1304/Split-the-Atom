package net.multyfora.sta.generator;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class GeneratorBlock extends KineticBlock implements IBE<GeneratorBlockEntity> {

    public static final EnumProperty<Axis> HORIZONTAL_AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<GeneratorCore> CORE = EnumProperty.create("core", GeneratorCore.class);
    public static final EnumProperty<GeneratorSegment> SEGMENT = EnumProperty.create("segment",
            GeneratorSegment.class);

    public GeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_AXIS, Axis.X)
                .setValue(CORE, GeneratorCore.SMALL).setValue(SEGMENT, GeneratorSegment.SINGLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_AXIS, CORE, SEGMENT);
    }

    public static boolean isGenerator(BlockState state) {
        return state.getBlock() instanceof GeneratorBlock;
    }

    @Nullable
    public static Axis axisOf(BlockState state) {
        return isGenerator(state) ? state.getValue(HORIZONTAL_AXIS) : null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getPlayer() == null || !context.getPlayer().isShiftKeyDown()) {
            Axis preferred = axisOf(context.getLevel().getBlockState(context.getClickedPos()
                    .relative(context.getClickedFace().getOpposite())));
            if (preferred != null) {
                return defaultBlockState().setValue(HORIZONTAL_AXIS, preferred);
            }
        }
        return defaultBlockState().setValue(HORIZONTAL_AXIS, context.getHorizontalDirection().getAxis());
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (oldState.getBlock() == state.getBlock() || isMoving) {
            return;
        }
        withBlockEntityDo(level, pos, GeneratorBlockEntity::queueConnectivityUpdate);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (state.getBlock() == newState.getBlock()) {
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        IBE.onRemove(state, level, pos, newState);
        if (be instanceof GeneratorBlockEntity generator) {
            ConnectivityHandler.splitMulti(generator);
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_AXIS);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return state.getValue(CORE) != GeneratorCore.NONE && face.getAxis() == state.getValue(HORIZONTAL_AXIS);
    }

    @Override
    protected boolean areStatesKineticallyEquivalent(BlockState oldState, BlockState newState) {
        return super.areStatesKineticallyEquivalent(oldState, newState)
                && (oldState.getValue(CORE) == GeneratorCore.NONE) == (newState.getValue(CORE) == GeneratorCore.NONE);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        Axis axis = state.getValue(HORIZONTAL_AXIS);
        return state.setValue(HORIZONTAL_AXIS, rotation.rotate(Direction.fromAxisAndDirection(axis,
                Direction.AxisDirection.POSITIVE)).getAxis());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    public Class<GeneratorBlockEntity> getBlockEntityClass() {
        return GeneratorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends GeneratorBlockEntity> getBlockEntityType() {
        return SplittheAtom.ELECTRIC_GENERATOR_ENTITY.get();
    }
}
