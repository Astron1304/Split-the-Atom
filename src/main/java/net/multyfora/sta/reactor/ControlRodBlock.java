package net.multyfora.sta.reactor;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonHeadBlock;
import com.simibubi.create.content.contraptions.pulley.PulleyBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ControlRodBlock extends Block {

    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    private static final VoxelShape SHAPE = box(4, 0, 4, 12, 16, 12);

    public ControlRodBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(UP, false).setValue(DOWN, false));
    }

    public static void registerMovementChecks() {
        BlockMovementChecks.registerAttachedCheck(ControlRodBlock::isAttachedTowards);
        BlockMovementChecks.registerAttachedCheck(ControlRodBlock::driveHoldsRods);
        BlockMovementChecks.registerMovementAllowedCheck((state, level, pos) -> isRope(state) && ropeEndsOnRod(level, pos)
                ? CheckResult.SUCCESS : CheckResult.PASS);
    }

    private static boolean isRope(BlockState state) {
        return state.getBlock() instanceof PulleyBlock.RopeBlock || state.getBlock() instanceof PulleyBlock.MagnetBlock;
    }

    private static CheckResult driveHoldsRods(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (direction != Direction.DOWN) {
            return CheckResult.PASS;
        }
        Block block = state.getBlock();
        if (block instanceof MechanicalPistonHeadBlock || block instanceof MechanicalPistonBlock) {
            return state.getValue(BlockStateProperties.FACING) == Direction.DOWN
                    && isRod(level.getBlockState(pos.below())) ? CheckResult.SUCCESS : CheckResult.PASS;
        }
        if (block instanceof PulleyBlock || isRope(state)) {
            return ropeEndsOnRod(level, pos) ? CheckResult.SUCCESS : CheckResult.PASS;
        }
        return CheckResult.PASS;
    }

    private static boolean ropeEndsOnRod(Level level, BlockPos pos) {
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int i = 0; i < 512; i++) {
            BlockState below = level.getBlockState(cursor.move(Direction.DOWN));
            if (!isRope(below)) {
                return isRod(below);
            }
        }
        return false;
    }

    private static CheckResult isAttachedTowards(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (!(state.getBlock() instanceof ControlRodBlock) || direction.getAxis() != Direction.Axis.Y) {
            return CheckResult.PASS;
        }
        return isRod(level.getBlockState(pos.relative(direction))) ? CheckResult.SUCCESS : CheckResult.PASS;
    }

    public static boolean isRod(BlockState state) {
        return state.getBlock() instanceof ControlRodBlock || ControlRodGuideBlock.holdsRod(state);
    }

    public static BlockState connect(BlockState state, BlockGetter level, BlockPos pos) {
        return state.setValue(UP, isRod(level.getBlockState(pos.above())))
                .setValue(DOWN, isRod(level.getBlockState(pos.below())));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connect(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        if (direction.getAxis() != Direction.Axis.Y) {
            return state;
        }
        return state.setValue(direction == Direction.UP ? UP : DOWN, isRod(neighbour));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
