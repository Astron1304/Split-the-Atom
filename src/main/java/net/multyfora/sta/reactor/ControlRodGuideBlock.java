package net.multyfora.sta.reactor;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.vat.SteelVatBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ControlRodGuideBlock extends SteelVatBlock {

    public static final MapCodec<ControlRodGuideBlock> CODEC = simpleCodec(ControlRodGuideBlock::new);
    public static final BooleanProperty ROD = BooleanProperty.create("rod");

    private static final VoxelShape BORE = box(3, 0, 3, 13, 16, 13);
    private static final VoxelShape OPEN = Shapes.join(Shapes.block(), BORE, BooleanOp.ONLY_FIRST);

    public ControlRodGuideBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(ROD, false));
    }

    public static void registerMovementChecks() {
        BlockMovementChecks.registerMovementNecessaryCheck((state, level, pos) -> state.getBlock() instanceof ControlRodGuideBlock
                ? state.getValue(ROD) ? CheckResult.SUCCESS : CheckResult.FAIL : CheckResult.PASS);
        BlockMovementChecks.registerMovementAllowedCheck((state, level, pos) -> state.getBlock() instanceof ControlRodGuideBlock
                ? CheckResult.SUCCESS : CheckResult.PASS);
        BlockMovementChecks.registerAttachedCheck(ControlRodGuideBlock::isAttachedTowards);
    }

    private static CheckResult isAttachedTowards(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (!holdsRod(state) || direction.getAxis() != Direction.Axis.Y) {
            return CheckResult.PASS;
        }
        return ControlRodBlock.isRod(level.getBlockState(pos.relative(direction))) ? CheckResult.SUCCESS
                : CheckResult.PASS;
    }

    public static boolean holdsRod(BlockState state) {
        return state.getBlock() instanceof ControlRodGuideBlock && state.getValue(ROD);
    }

    public static boolean acceptsRod(BlockState state) {
        return state.getBlock() instanceof ControlRodGuideBlock && !state.getValue(ROD);
    }

    public static BlockState rodTaken(BlockState state) {
        return state.setValue(ROD, false);
    }

    public static BlockState rodPlaced(BlockState state) {
        return state.setValue(ROD, true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ROD);
    }

    @Override
    public MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(ROD) ? Shapes.block() : OPEN;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return OPEN;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (state.getValue(ROD) && !newState.is(this) && !level.isClientSide && !movedByPiston) {
            popResource(level, pos, SplittheAtom.CONTROL_ROD_ITEM.get().getDefaultInstance());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
