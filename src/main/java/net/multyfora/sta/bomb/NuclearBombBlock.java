package net.multyfora.sta.bomb;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class NuclearBombBlock extends NuclearBombFootprintBlock implements IBE<NuclearBombBlockEntity>, IWrenchable {

    public static final BooleanProperty ARMED = BlockStateProperties.TRIGGERED;

    public NuclearBombBlock(NuclearBombTier tier, Properties properties) {
        super(tier, properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(ARMED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(properties -> new NuclearBombBlock(tier(), properties));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ARMED);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            checkSignal(state, level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !movedByPiston && !level.isClientSide
                && level.getBlockEntity(pos) instanceof NuclearBombBlockEntity bomb && bomb.fuseType().present()) {
            Block.popResource(level, pos, bomb.takeFuse());
        }
        if (!state.is(newState.getBlock()) && !movedByPiston && !level.isClientSide
                && level.getBlockEntity(pos) instanceof NuclearBombBlockEntity bomb) {
            Block.popResource(level, pos, bomb.recase(BombCasing.DEFAULT));
        }
        IBE.onRemove(state, level, pos, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
            boolean isMoving) {
        checkSignal(state, level, pos);
    }

    void checkSignal(BlockState state, Level level, BlockPos master) {
        if (level.isClientSide || !(level.getBlockEntity(master) instanceof NuclearBombBlockEntity bomb)) {
            return;
        }
        Direction facing = state.getValue(FACING);
        boolean signal = level.hasNeighborSignal(master);
        for (int[] c : tier().cells()) {
            if (signal) {
                break;
            }
            signal = level.hasNeighborSignal(tier().world(master, c[0], c[1], c[2], facing));
        }
        bomb.redstone(signal);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof NuclearBombBlockEntity bomb) || !bomb.armed()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            Player player = context.getPlayer();
            bomb.disarm(player);
            if (player != null) {
                player.displayClientMessage(Component.translatable("sta.nuclear_bomb.defused")
                        .withStyle(ChatFormatting.GREEN), true);
            }
            IWrenchable.playRotateSound(level, context.getClickedPos());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof NuclearBombBlockEntity bomb)
                || !bomb.fuseType().present()) {
            return IWrenchable.super.onSneakWrenched(state, context);
        }
        Player player = context.getPlayer();
        if (bomb.armed()) {
            if (player != null && !level.isClientSide) {
                player.displayClientMessage(Component.translatable("sta.nuclear_bomb.fuse_armed")
                        .withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            ItemStack fuse = bomb.takeFuse();
            if (player == null || !player.getInventory().add(fuse)) {
                Block.popResource(level, context.getClickedPos(), fuse);
            }
            IWrenchable.playRemoveSound(level, context.getClickedPos());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public Class<NuclearBombBlockEntity> getBlockEntityClass() {
        return NuclearBombBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends NuclearBombBlockEntity> getBlockEntityType() {
        return SplittheAtom.NUCLEAR_BOMB_ENTITY.get();
    }

    @Nullable
    public static NuclearBombBlockEntity bombAt(Level level, BlockPos pos) {
        BlockPos master = NuclearBombBlockEntity.masterOf(level, pos);
        return master != null && level.getBlockEntity(master) instanceof NuclearBombBlockEntity bomb ? bomb : null;
    }
}
