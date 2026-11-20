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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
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
        if (level.isClientSide || state.is(oldState.getBlock())) {
            return;
        }
        Direction facing = state.getValue(FACING);
        checkSignal(state, level, pos, pos);
        for (int[] c : tier().cells()) {
            checkSignal(state, level, pos, tier().world(pos, c[0], c[1], c[2], facing));
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
            boolean isMoving) {
        checkSignal(state, level, pos, pos);
    }

    void checkSignal(BlockState state, Level level, BlockPos master, BlockPos cell) {
        if (!level.isClientSide && !state.getValue(ARMED) && level.hasNeighborSignal(cell)
                && level.getBlockEntity(master) instanceof NuclearBombBlockEntity bomb) {
            bomb.arm();
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!state.getValue(ARMED) || !(level.getBlockEntity(context.getClickedPos()) instanceof NuclearBombBlockEntity bomb)) {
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
    public Class<NuclearBombBlockEntity> getBlockEntityClass() {
        return NuclearBombBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends NuclearBombBlockEntity> getBlockEntityType() {
        return SplittheAtom.NUCLEAR_BOMB_ENTITY.get();
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return state.getValue(ARMED) ? (tickerLevel, pos, tickerState, be) -> {
            if (be instanceof NuclearBombBlockEntity bomb) {
                bomb.tick();
            }
        } : null;
    }
}
