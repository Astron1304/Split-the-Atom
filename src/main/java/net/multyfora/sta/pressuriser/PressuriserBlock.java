package net.multyfora.sta.pressuriser;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.kinetics.base.HorizontalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.createmod.catnip.data.Iterate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.templates.EmptyFluidHandler;

public class PressuriserBlock extends HorizontalAxisKineticBlock
        implements IBE<PressuriserBlockEntity>, IProxyHoveringInformation {

    public static final MapCodec<PressuriserBlock> CODEC = simpleCodec(PressuriserBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    private static final VoxelShape LOWER_SHAPE = Shapes.or(
            box(1.0D, 0.0D, 1.0D, 15.0D, 3.0D, 15.0D),
            box(2.0D, 3.0D, 2.0D, 14.0D, 16.0D, 14.0D));
    private static final VoxelShape UPPER_BODY = Shapes.or(
            box(1.0D, 0.0D, 1.0D, 15.0D, 1.0D, 15.0D),
            box(2.0D, 1.0D, 2.0D, 14.0D, 4.0D, 14.0D),
            box(1.0D, 4.0D, 1.0D, 15.0D, 12.0D, 15.0D),
            box(5.0D, 12.0D, 5.0D, 11.0D, 15.0D, 11.0D),
            box(7.0D, 15.0D, 7.0D, 9.0D, 16.0D, 9.0D));
    private static final VoxelShape UPPER_X_SHAPE = Shapes.or(UPPER_BODY, box(0.0D, 5.0D, 5.0D, 16.0D, 11.0D, 11.0D));
    private static final VoxelShape UPPER_Z_SHAPE = Shapes.or(UPPER_BODY, box(5.0D, 5.0D, 0.0D, 11.0D, 11.0D, 16.0D));

    public PressuriserBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    public MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF);
        super.createBlockStateDefinition(builder);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.FluidHandler.BLOCK,
                (level, pos, state, be, side) -> side == Direction.DOWN && !isUpper(state)
                        ? EmptyFluidHandler.INSTANCE
                        : null,
                SplittheAtom.PRESSURISER.get());
    }

    public static boolean isUpper(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    public static BlockPos upperOf(BlockPos pos, BlockState state) {
        return isUpper(state) ? pos : pos.above();
    }

    public static BlockPos lowerOf(BlockPos pos, BlockState state) {
        return isUpper(state) ? pos.below() : pos;
    }

    public static boolean isPortFacing(BlockState state, Direction towardsPressuriser) {
        return state.getBlock() instanceof PressuriserBlock && !isUpper(state)
                && towardsPressuriser == Direction.UP;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxBuildHeight() - 1 || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        Direction.Axis axis = preferredAxis(level, pos.above());
        if (axis == null) {
            axis = context.getHorizontalDirection().getClockWise().getAxis();
        }
        return defaultBlockState().setValue(HORIZONTAL_AXIS, axis).setValue(HALF, DoubleBlockHalf.LOWER);
    }

    private static Direction.Axis preferredAxis(Level level, BlockPos head) {
        Direction preferred = null;
        for (Direction side : Iterate.horizontalDirections) {
            BlockPos neighbour = head.relative(side);
            BlockState state = level.getBlockState(neighbour);
            if (state.getBlock() instanceof IRotate rotate
                    && rotate.hasShaftTowards(level, neighbour, state, side.getOpposite())) {
                if (preferred != null && preferred.getAxis() != side.getAxis()) {
                    return null;
                }
                preferred = side;
            }
        }
        return preferred == null ? null : preferred.getAxis();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        super.setPlacedBy(level, pos.above(), level.getBlockState(pos.above()), placer, stack);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!isUpper(state)) {
            return true;
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && !isUpper(below);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis() == Direction.Axis.Y && (direction == Direction.UP) != isUpper(state)) {
            boolean partner = neighbour.is(this) && isUpper(neighbour) != isUpper(state);
            return partner ? state : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && isUpper(state)) {
            BlockPos below = pos.below();
            BlockState lower = level.getBlockState(below);
            if (lower.is(this) && !isUpper(lower)) {
                level.setBlock(below, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, below, Block.getId(lower));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return isUpper(state) && super.hasShaftTowards(world, pos, state, face);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        BlockState turned = getRotatedBlockState(state, Direction.UP);
        if (turned == state) {
            return InteractionResult.PASS;
        }
        Direction.Axis axis = turned.getValue(HORIZONTAL_AXIS);
        BlockPos lower = lowerOf(clicked, state);
        BlockPos upper = upperOf(clicked, state);
        level.setBlock(lower, level.getBlockState(lower).setValue(HORIZONTAL_AXIS, axis), Block.UPDATE_CLIENTS);
        KineticBlockEntity.switchToBlockState(level, upper, level.getBlockState(upper).setValue(HORIZONTAL_AXIS, axis));
        IWrenchable.playRotateSound(level, clicked);
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        return upperOf(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!isUpper(state)) {
            return LOWER_SHAPE;
        }
        return state.getValue(HORIZONTAL_AXIS) == Direction.Axis.X ? UPPER_X_SHAPE : UPPER_Z_SHAPE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? IBE.super.newBlockEntity(pos, state) : null;
    }

    @Override
    public <S extends BlockEntity> BlockEntityTicker<S> getTicker(Level level, BlockState state,
            BlockEntityType<S> type) {
        return isUpper(state) ? IBE.super.getTicker(level, state, type) : null;
    }

    @Override
    public Class<PressuriserBlockEntity> getBlockEntityClass() {
        return PressuriserBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PressuriserBlockEntity> getBlockEntityType() {
        return SplittheAtom.PRESSURISER_ENTITY.get();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
