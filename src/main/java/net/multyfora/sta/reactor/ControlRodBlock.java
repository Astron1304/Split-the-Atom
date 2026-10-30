package net.multyfora.sta.reactor;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ControlRodBlock extends Block {

    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 16, 13);

    public ControlRodBlock(Properties properties) {
        super(properties);
    }

    public static void registerMovementChecks() {
        BlockMovementChecks.registerAttachedCheck(ControlRodBlock::isAttachedTowards);
    }

    private static CheckResult isAttachedTowards(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (!(state.getBlock() instanceof ControlRodBlock) || direction.getAxis() != Direction.Axis.Y) {
            return CheckResult.PASS;
        }
        return level.getBlockState(pos.relative(direction)).getBlock() instanceof ControlRodBlock
                ? CheckResult.SUCCESS : CheckResult.PASS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
