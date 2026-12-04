package net.multyfora.sta.reactor;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.mojang.serialization.MapCodec;

import net.multyfora.sta.pressuriser.PressuriserBlock;
import net.multyfora.sta.tank.ReinforcedTankBlock;
import net.multyfora.sta.vat.SteelVatBlock;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ReactorHeatPipeBlock extends Block implements SimpleWaterloggedBlock {

    public static final MapCodec<ReactorHeatPipeBlock> CODEC = simpleCodec(ReactorHeatPipeBlock::new);

    public enum Side implements StringRepresentable {
        NONE, PIPE, PORT, NOZZLE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean connected() {
            return this != NONE;
        }
    }

    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public static final Map<Direction, EnumProperty<Side>> SIDES = new EnumMap<>(Direction.class);

    static {
        for (Direction direction : Direction.values()) {
            SIDES.put(direction, EnumProperty.create(direction.getSerializedName(), Side.class));
        }
    }

    private static final double TUBE_MIN = 4.0D;
    private static final double TUBE_MAX = 12.0D;
    private static final double COLLAR_MIN = 3.0D;
    private static final double COLLAR_MAX = 13.0D;
    private static final double FLANGE_MIN = 2.0D;
    private static final double FLANGE_MAX = 14.0D;
    private static final double FLANGE_DEPTH = 2.0D;

    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

    public ReactorHeatPipeBlock(Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any().setValue(WATERLOGGED, false);
        for (EnumProperty<Side> side : SIDES.values()) {
            state = state.setValue(side, Side.NONE);
        }
        registerDefaultState(state);
        for (BlockState possible : stateDefinition.getPossibleStates()) {
            shapes.put(possible, makeShape(possible));
        }
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDES.values().toArray(EnumProperty[]::new));
        builder.add(WATERLOGGED);
    }

    public static Side sideFacing(BlockState neighbour, Direction towards) {
        Block block = neighbour.getBlock();
        if (block instanceof ReactorHeatPipeBlock) {
            return Side.PIPE;
        }
        if (block instanceof ReinforcedTankBlock || PressuriserBlock.isPortFacing(neighbour, towards)
                || HeatPipeNetwork.isPump(neighbour)
                        && neighbour.getValue(BlockStateProperties.FACING).getAxis() == towards.getAxis()) {
            return Side.PORT;
        }
        if (block instanceof SteelVatBlock && neighbour.hasProperty(SteelVatBlock.PORT)
                && neighbour.getValue(SteelVatBlock.PORT) != SteelVatStructure.Port.NONE
                && neighbour.getValue(SteelVatBlock.FACING) == towards.getOpposite()) {
            return Side.NOZZLE;
        }
        return Side.NONE;
    }

    public BlockState connected(BlockGetter level, BlockPos pos) {
        BlockState state = defaultBlockState().setValue(WATERLOGGED,
                level.getFluidState(pos).getType() == Fluids.WATER);
        for (Direction direction : Direction.values()) {
            state = state.setValue(SIDES.get(direction),
                    sideFacing(level.getBlockState(pos.relative(direction)), direction));
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connected(context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return state.setValue(SIDES.get(direction), sideFacing(neighborState, direction));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide || oldState.is(this)) {
            return;
        }
        BlockState wired = connected(level, pos);
        if (wired != state) {
            level.setBlock(pos, wired, Block.UPDATE_ALL);
        }
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(SIDES.get(rotation.rotate(direction)), state.getValue(SIDES.get(direction)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState flipped = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            flipped = flipped.setValue(SIDES.get(mirror.mirror(direction)), state.getValue(SIDES.get(direction)));
        }
        return flipped;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.getOrDefault(state, Shapes.block());
    }

    private static VoxelShape makeShape(BlockState state) {
        VoxelShape shape = Block.box(TUBE_MIN, TUBE_MIN, TUBE_MIN, TUBE_MAX, TUBE_MAX, TUBE_MAX);
        Direction only = null;
        int connections = 0;
        boolean bent = false;
        for (Direction direction : Direction.values()) {
            Side side = state.getValue(SIDES.get(direction));
            if (!side.connected()) {
                continue;
            }
            connections++;
            only = direction;
            shape = Shapes.or(shape, arm(direction, TUBE_MIN, TUBE_MAX, 0.0D, 8.0D),
                    arm(direction, COLLAR_MIN, COLLAR_MAX, 0.0D, 1.0D));
            if (side == Side.PORT) {
                shape = Shapes.or(shape, arm(direction, FLANGE_MIN, FLANGE_MAX, 0.0D, FLANGE_DEPTH),
                        arm(direction, COLLAR_MIN, COLLAR_MAX, FLANGE_DEPTH, FLANGE_DEPTH + 1.0D));
            }
            for (Direction other : Direction.values()) {
                if (other.getAxis() != direction.getAxis() && state.getValue(SIDES.get(other)).connected()) {
                    bent = true;
                }
            }
        }
        if (bent) {
            shape = Shapes.or(shape, Block.box(COLLAR_MIN, COLLAR_MIN, COLLAR_MIN, COLLAR_MAX, COLLAR_MAX, COLLAR_MAX));
        }
        if (connections == 0) {
            for (Direction end : new Direction[] { Direction.NORTH, Direction.SOUTH }) {
                shape = Shapes.or(shape, arm(end, TUBE_MIN, TUBE_MAX, 0.0D, 8.0D),
                        arm(end, FLANGE_MIN, FLANGE_MAX, 0.0D, FLANGE_DEPTH));
            }
        } else if (connections == 1) {
            shape = Shapes.or(shape, arm(only.getOpposite(), COLLAR_MIN, COLLAR_MAX, 6.0D, 8.0D),
                    arm(only.getOpposite(), 5.0D, 11.0D, 5.0D, 6.0D));
        }
        return shape.optimize();
    }

    private static VoxelShape arm(Direction direction, double min, double max, double near, double far) {
        double lo = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16.0D - far : near;
        double hi = direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16.0D - near : far;
        return switch (direction.getAxis()) {
            case X -> Block.box(lo, min, min, hi, max, max);
            case Y -> Block.box(min, lo, min, max, hi, max);
            case Z -> Block.box(min, min, lo, max, max, hi);
        };
    }
}
