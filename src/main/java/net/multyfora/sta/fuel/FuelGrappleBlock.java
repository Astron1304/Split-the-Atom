package net.multyfora.sta.fuel;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock;
import com.simibubi.create.content.contraptions.pulley.PulleyBlockEntity;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FuelGrappleBlock extends Block implements IBE<FuelGrappleBlockEntity> {

    public static final BooleanProperty LATCHED = BooleanProperty.create("latched");

    private static final VoxelShape SHAPE = Shapes.or(box(3, 0, 3, 13, 3, 13), box(2, 3, 2, 14, 10, 14),
            box(4, 10, 4, 12, 12, 12), box(6, 12, 6, 10, 16, 10));

    public FuelGrappleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LATCHED, false));
    }

    public static void registerMovementChecks() {
        BlockMovementChecks.registerAttachedCheck(FuelGrappleBlock::isAttachedTowards);
    }

    private static CheckResult isAttachedTowards(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (direction.getAxis() != Direction.Axis.Y) {
            return CheckResult.PASS;
        }
        if (state.getBlock() instanceof FuelGrappleBlock) {
            return direction == Direction.DOWN && holds(state, level.getBlockState(pos.below())) ? CheckResult.SUCCESS
                    : CheckResult.PASS;
        }
        if (!(state.getBlock() instanceof FuelRodBlock)) {
            return CheckResult.PASS;
        }
        BlockState next = level.getBlockState(pos.relative(direction));
        if (next.getBlock() instanceof FuelRodBlock) {
            return CheckResult.SUCCESS;
        }
        return direction == Direction.UP && holds(next, state) ? CheckResult.SUCCESS : CheckResult.PASS;
    }

    public static boolean holds(BlockState grapple, BlockState below) {
        return grapple.getBlock() instanceof FuelGrappleBlock && grapple.getValue(LATCHED)
                && below.getBlock() instanceof FuelRodBlock;
    }

    public static boolean headsPiston(BlockGetter level, BlockPos piston) {
        BlockState state = level.getBlockState(piston);
        if (!MechanicalPistonBlock.isPiston(state)) {
            return false;
        }
        Direction facing = state.getValue(BlockStateProperties.FACING);
        BlockPos.MutableBlockPos cursor = piston.mutable();
        for (int i = 0; i <= MechanicalPistonBlock.maxAllowedPistonPoles(); i++) {
            BlockState next = level.getBlockState(cursor.move(facing));
            if (next.getBlock() instanceof FuelGrappleBlock) {
                return true;
            }
            if (!MechanicalPistonBlock.isExtensionPole(next)
                    || next.getValue(BlockStateProperties.FACING).getAxis() != facing.getAxis()) {
                return false;
            }
        }
        return false;
    }

    public static boolean headsPulley(PulleyBlockEntity pulley) {
        AbstractContraptionEntity moving = pulley.getAttachedContraption();
        if (moving != null) {
            StructureTemplate.StructureBlockInfo anchor = moving.getContraption().getBlocks().get(BlockPos.ZERO);
            return anchor != null && anchor.state().getBlock() instanceof FuelGrappleBlock;
        }
        Level level = pulley.getLevel();
        return level != null && level.getBlockState(pulley.getBlockPos().below()).getBlock() instanceof FuelGrappleBlock;
    }

    public static boolean resting(BlockGetter level, BlockPos grapple) {
        BlockPos.MutableBlockPos cursor = grapple.mutable().move(Direction.DOWN);
        while (level.getBlockState(cursor).getBlock() instanceof FuelRodBlock) {
            cursor.move(Direction.DOWN);
        }
        BlockState under = level.getBlockState(cursor);
        return !under.isAir() && !under.canBeReplaced();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LATCHED);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (movedByPiston && !level.isClientSide && !oldState.is(this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        withBlockEntityDo(level, pos, grapple -> grapple.setDown(level));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hitResult) {
        if (!level.isClientSide) {
            latch(level, pos, state, !state.getValue(LATCHED));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void latch(Level level, BlockPos pos, BlockState state, boolean latched) {
        if (state.getValue(LATCHED) == latched) {
            return;
        }
        level.setBlock(pos, state.setValue(LATCHED, latched), Block.UPDATE_ALL);
        level.playSound(null, pos, latched ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN,
                SoundSource.BLOCKS, 0.8F, latched ? 0.8F : 1.1F);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston) {
            IBE.onRemove(state, level, pos, newState);
        }
    }

    @Override
    public Class<FuelGrappleBlockEntity> getBlockEntityClass() {
        return FuelGrappleBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FuelGrappleBlockEntity> getBlockEntityType() {
        return SplittheAtom.FUEL_GRAPPLE_ENTITY.get();
    }
}
