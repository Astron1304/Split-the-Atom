package net.multyfora.sta.pump;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.foundation.block.IBE;

import net.createmod.catnip.math.VoxelShaper;
import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.ticks.TickPriority;

public class IndustrialPumpBlock extends DirectionalKineticBlock implements ICogWheel, IBE<IndustrialPumpBlockEntity> {

    public static final MapCodec<IndustrialPumpBlock> CODEC = simpleCodec(IndustrialPumpBlock::new);

    private static final VoxelShaper SHAPES = VoxelShaper.forAxis(Shapes.or(box(2, 0, 2, 14, 5, 14),
            box(3, 5, 3, 13, 11, 13), box(2, 11, 2, 14, 16, 14)), Direction.Axis.Y);

    public IndustrialPumpBlock(Properties properties) {
        super(properties);
    }

    public IndustrialPumpBlock() {
        this(Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.COPPER_BLOCK).noOcclusion());
    }

    @Override
    public MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING).getAxis());
    }

    @Override
    public BlockState getRotatedBlockState(BlockState originalState, Direction targetedFace) {
        return originalState.setValue(FACING, originalState.getValue(FACING).getOpposite());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState toPlace = super.getStateForPlacement(context);
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        boolean sneaking = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        Direction looking = context.getNearestLookingDirection();
        Direction target = sneaking ? looking : looking.getOpposite();
        Direction best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction d : Direction.values()) {
            BlockPos adjacent = pos.relative(d);
            if (!FluidPipeBlock.canConnectTo(level, adjacent, level.getBlockState(adjacent), d)) {
                continue;
            }
            double distance = Vec3.atLowerCornerOf(d.getNormal()).distanceTo(Vec3.atLowerCornerOf(target.getNormal()));
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = d;
            }
        }
        if (best != null && best.getAxis() != target.getAxis() && !sneaking) {
            return toPlace.setValue(FACING, best);
        }
        return toPlace;
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public void neighborChanged(BlockState state, Level world, BlockPos pos, Block otherBlock, BlockPos neighborPos,
                                boolean isMoving) {
        Direction d = FluidPropagator.validateNeighbourChange(state, world, pos, otherBlock, neighborPos, isMoving);
        if (d == null)
            return;
        if (!isOpenAt(state, d))
            return;
        world.scheduleTick(pos, this, 1, TickPriority.HIGH);
    }

    public static boolean isIndustrialPump(BlockState state) {
        return state.getBlock() instanceof IndustrialPumpBlock;
    }

    public static boolean isOpenAt(BlockState state, Direction d) {
        return d.getAxis() == state.getValue(FACING).getAxis();
    }

    @Override
    public void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource r) {
        FluidPropagator.propagateChangedPipe(world, pos, state);
        if (world.getBlockEntity(pos) instanceof IndustrialPumpBlockEntity pump)
            pump.updatePressureChange();
    }

    @Override
    public void onPlace(BlockState state, Level world, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, world, pos, oldState, isMoving);
        if (world.isClientSide)
            return;
        if (state != oldState)
            world.scheduleTick(pos, this, 1, TickPriority.HIGH);

        if (isIndustrialPump(state) && isIndustrialPump(oldState) && state.getValue(FACING) == oldState.getValue(FACING)
                .getOpposite()) {
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (!(blockEntity instanceof IndustrialPumpBlockEntity pump))
                return;
            pump.pressureUpdate = true;
        }
    }

    @Override
    public void onRemove(BlockState state, Level world, BlockPos pos, BlockState newState, boolean isMoving) {
        boolean blockTypeChanged = !state.is(newState.getBlock());
        if (blockTypeChanged && !world.isClientSide)
            FluidPropagator.propagateChangedPipe(world, pos, state);
        super.onRemove(state, world, pos, newState, isMoving);
    }

    @Override
    public Class<IndustrialPumpBlockEntity> getBlockEntityClass() {
        return IndustrialPumpBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends IndustrialPumpBlockEntity> getBlockEntityType() {
        return SplittheAtom.INDUSTRIAL_PUMP_ENTITY.get();
    }
}
