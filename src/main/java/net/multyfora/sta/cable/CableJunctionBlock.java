package net.multyfora.sta.cable;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class CableJunctionBlock extends Block implements IBE<CableJunctionBlockEntity>, IWrenchable {

    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<Axis> AXIS = BlockStateProperties.AXIS;

    private final boolean merger;

    public CableJunctionBlock(boolean merger, Properties properties) {
        super(properties);
        this.merger = merger;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(AXIS, Axis.Y));
    }

    public boolean merger() {
        return merger;
    }

    public static Axis closedAxis(BlockState state) {
        Axis axis = state.getValue(AXIS);
        Axis facing = state.getValue(FACING).getAxis();
        if (axis != facing) {
            return axis;
        }
        return facing == Axis.Y ? Axis.X : Axis.Y;
    }

    public static boolean hasPort(BlockState state, Direction face) {
        return face.getAxis() != closedAxis(state);
    }

    private static Axis third(Axis a, Axis b) {
        for (Axis axis : Axis.values()) {
            if (axis != a && axis != b) {
                return axis;
            }
        }
        return a;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction against = context.getClickedFace().getOpposite();
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown() && against.getAxis() == Axis.Y) {
            Axis closed = context.getHorizontalDirection().getClockWise().getAxis();
            return defaultBlockState().setValue(FACING, against).setValue(AXIS, closed);
        }
        Direction facing = against.getAxis() == Axis.Y ? context.getHorizontalDirection().getOpposite() : against;
        return defaultBlockState().setValue(FACING, facing).setValue(AXIS, Axis.Y);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        CableNet.changed();
        super.onPlace(state, level, pos, oldState, moved);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        CableNet.changed();
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        Axis around = context.getClickedFace().getAxis();
        Direction facing = state.getValue(FACING);
        Axis closed = closedAxis(state);
        BlockState turned;
        if (facing.getAxis() == around) {
            turned = state.setValue(AXIS, third(around, closed));
        } else {
            turned = state.setValue(FACING, facing.getClockWise(around))
                    .setValue(AXIS, closed == around ? closed : third(around, closed));
        }
        level.setBlock(context.getClickedPos(), turned, 3);
        IWrenchable.playRotateSound(level, context.getClickedPos());
        return InteractionResult.SUCCESS;
    }

    private static Axis turnedAxis(Axis axis, Rotation rotation) {
        if (axis == Axis.Y || rotation == Rotation.NONE || rotation == Rotation.CLOCKWISE_180) {
            return axis;
        }
        return axis == Axis.X ? Axis.Z : Axis.X;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)))
                .setValue(AXIS, turnedAxis(closedAxis(state), rotation));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public Class<CableJunctionBlockEntity> getBlockEntityClass() {
        return CableJunctionBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CableJunctionBlockEntity> getBlockEntityType() {
        return SplittheAtom.CABLE_JUNCTION_ENTITY.get();
    }
}
