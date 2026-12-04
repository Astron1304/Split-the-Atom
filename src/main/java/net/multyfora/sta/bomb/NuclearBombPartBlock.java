package net.multyfora.sta.bomb;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class NuclearBombPartBlock extends Block implements IWrenchable, IProxyHoveringInformation {

    public static final MapCodec<NuclearBombPartBlock> CODEC = simpleCodec(NuclearBombPartBlock::new);

    public static final EnumProperty<NuclearBombTier> TIER = EnumProperty.create("tier", NuclearBombTier.class,
            NuclearBombTier.MEDIUM, NuclearBombTier.LARGE, NuclearBombTier.MEDIUM_STAND, NuclearBombTier.LARGE_STAND);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 224);

    public NuclearBombPartBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TIER, NuclearBombTier.MEDIUM)
                .setValue(FACING, Direction.NORTH).setValue(CELL, 0));
    }

    public static BlockState state(NuclearBombTier tier, Direction facing, int cell) {
        return SplittheAtom.NUCLEAR_BOMB_PART.get().defaultBlockState().setValue(TIER, tier).setValue(FACING, facing)
                .setValue(CELL, cell);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TIER, FACING, CELL);
    }

    private static boolean inRange(BlockState state) {
        NuclearBombTier tier = state.getValue(TIER);
        return state.getValue(CELL) < tier.length() * tier.height() * tier.width();
    }

    public static BlockPos masterPos(BlockState state, BlockPos pos) {
        return master(state, pos);
    }

    static BlockPos master(BlockState state, BlockPos pos) {
        return state.getValue(TIER).masterOf(pos, state.getValue(CELL), state.getValue(FACING));
    }

    @Nullable
    static BlockPos liveMaster(BlockState state, BlockGetter level, BlockPos pos) {
        if (!inRange(state)) {
            return null;
        }
        BlockPos master = master(state, pos);
        return level.getBlockState(master).getBlock() instanceof NuclearBombFootprintBlock block
                && block.tier() == state.getValue(TIER) ? master : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getCollisionShape(state, level, pos, context);
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return inRange(state) && !state.getValue(TIER).collisionFrom(state.getValue(FACING), state.getValue(CELL)).isEmpty()
                ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return inRange(state) ? state.getValue(TIER).collisionFrom(state.getValue(FACING), state.getValue(CELL))
                : Shapes.empty();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
            boolean isMoving) {
        BlockPos master = liveMaster(state, level, pos);
        if (master == null) {
            if (!level.isClientSide) {
                level.removeBlock(pos, false);
            }
            return;
        }
        BlockState masterState = level.getBlockState(master);
        if (masterState.getBlock() instanceof NuclearBombBlock bomb) {
            bomb.checkSignal(masterState, level, master);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos master = liveMaster(state, level, pos);
        if (master != null && !level.isClientSide && player.isCreative()) {
            level.destroyBlock(master, false);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && !movedByPiston) {
            BlockPos master = liveMaster(state, level, pos);
            if (master != null) {
                level.destroyBlock(master, true);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos master = liveMaster(state, level, context.getClickedPos());
        if (master == null) {
            return InteractionResult.PASS;
        }
        BlockState masterState = level.getBlockState(master);
        return ((IWrenchable) masterState.getBlock()).onWrenched(masterState, atMaster(context, master));
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos master = liveMaster(state, level, context.getClickedPos());
        if (master == null) {
            return InteractionResult.PASS;
        }
        BlockState masterState = level.getBlockState(master);
        return ((IWrenchable) masterState.getBlock()).onSneakWrenched(masterState, atMaster(context, master));
    }

    private static UseOnContext atMaster(UseOnContext context, BlockPos master) {
        return new UseOnContext(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(),
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), master, context.isInside()));
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        BlockPos master = liveMaster(state, level, pos);
        return master != null ? master : pos;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
            Player player) {
        BlockPos master = liveMaster(state, level, pos);
        return master != null ? level.getBlockState(master).getBlock().asItem().getDefaultInstance() : ItemStack.EMPTY;
    }
}
