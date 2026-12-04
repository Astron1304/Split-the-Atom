package net.multyfora.sta.cable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class CableShape {

    public static final Map<Direction, BooleanProperty> SIDES = PipeBlock.PROPERTY_BY_DIRECTION;
    public static final int MAX_CONNECTIONS = 2;

    private CableShape() {
    }

    public static boolean isCable(BlockState state) {
        return state.getBlock() instanceof CableBlock || state.getBlock() instanceof EncasedCableBlock;
    }

    public static boolean insulated(BlockState state) {
        if (state.getBlock() instanceof CableBlock cable) {
            return cable.insulated();
        }
        return state.getBlock() instanceof EncasedCableBlock && state.getValue(EncasedCableBlock.INSULATED);
    }

    public static boolean connected(BlockState state, Direction side) {
        return state.getValue(SIDES.get(side));
    }

    public static int count(BlockState state) {
        int count = 0;
        for (Direction side : Direction.values()) {
            if (connected(state, side)) {
                count++;
            }
        }
        return count;
    }

    public static boolean hasPort(BlockState state, Direction face) {
        if (state.getBlock() instanceof CableConnectorBlock) {
            return state.getValue(CableConnectorBlock.FACING).getOpposite() == face;
        }
        return state.getBlock() instanceof CableJunctionBlock && CableJunctionBlock.hasPort(state, face);
    }

    public static boolean accepts(BlockGetter level, BlockPos pos, Direction towards) {
        BlockState neighbour = level.getBlockState(pos.relative(towards));
        Direction back = towards.getOpposite();
        if (isCable(neighbour)) {
            return connected(neighbour, back) || count(neighbour) < MAX_CONNECTIONS;
        }
        return hasPort(neighbour, back);
    }

    public static BlockState copySides(BlockState from, BlockState to) {
        for (Direction side : Direction.values()) {
            to = to.setValue(SIDES.get(side), connected(from, side));
        }
        if (from.hasProperty(BlockStateProperties.WATERLOGGED) && to.hasProperty(BlockStateProperties.WATERLOGGED)) {
            to = to.setValue(BlockStateProperties.WATERLOGGED, from.getValue(BlockStateProperties.WATERLOGGED));
        }
        return to;
    }

    public static BlockState cleared(BlockState state) {
        for (Direction side : Direction.values()) {
            state = state.setValue(SIDES.get(side), false);
        }
        return state;
    }

    public static BlockState laid(BlockGetter level, BlockPos pos, BlockState state, List<Direction> order) {
        for (Direction side : order) {
            if (count(state) >= MAX_CONNECTIONS) {
                break;
            }
            if (!connected(state, side) && accepts(level, pos, side)) {
                state = state.setValue(SIDES.get(side), true);
            }
        }
        return state;
    }

    public static BlockState placed(BlockPlaceContext context, BlockState state) {
        List<Direction> order = new ArrayList<>();
        Direction against = context.getClickedFace().getOpposite();
        order.add(against);
        order.add(against.getOpposite());
        for (Direction side : context.getNearestLookingDirections()) {
            if (!order.contains(side)) {
                order.add(side);
            }
        }
        return laid(context.getLevel(), context.getClickedPos(), state, order);
    }

    public static BlockState updated(BlockState state, Direction side, BlockState neighbour) {
        boolean mine = connected(state, side);
        Direction back = side.getOpposite();
        boolean wanted = isCable(neighbour)
                ? connected(neighbour, back) || count(neighbour) < MAX_CONNECTIONS
                : hasPort(neighbour, back);
        if (mine && !wanted) {
            return state.setValue(SIDES.get(side), false);
        }
        if (!mine && wanted && count(state) < MAX_CONNECTIONS) {
            return state.setValue(SIDES.get(side), true);
        }
        return state;
    }

    public static void relay(Level level, BlockPos pos, Direction preferred) {
        BlockState state = level.getBlockState(pos);
        if (!isCable(state)) {
            return;
        }
        level.setBlock(pos, cleared(state), 3);
        List<Direction> order = new ArrayList<>();
        if (preferred != null) {
            order.add(preferred);
            order.add(preferred.getOpposite());
        }
        for (Direction side : Direction.values()) {
            if (!order.contains(side)) {
                order.add(side);
            }
        }
        BlockState now = level.getBlockState(pos);
        if (isCable(now)) {
            level.setBlock(pos, laid(level, pos, cleared(now), order), 3);
        }
    }

    public static boolean straight(BlockState state) {
        if (count(state) != 2) {
            return false;
        }
        for (Direction side : Direction.values()) {
            if (connected(state, side) != connected(state, side.getOpposite())) {
                return false;
            }
        }
        return true;
    }

    public static BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction side : Direction.values()) {
            turned = turned.setValue(SIDES.get(rotation.rotate(side)), connected(state, side));
        }
        return turned;
    }

    public static BlockState mirror(BlockState state, Mirror mirror) {
        BlockState flipped = state;
        for (Direction side : Direction.values()) {
            flipped = flipped.setValue(SIDES.get(mirror.mirror(side)), connected(state, side));
        }
        return flipped;
    }
}
