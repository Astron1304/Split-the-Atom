package net.multyfora.sta.pressuriser;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class PressuriserBlock extends Block implements IBE<PressuriserBlockEntity> {

    public static final MapCodec<PressuriserBlock> CODEC = simpleCodec(PressuriserBlock::new);

    public PressuriserBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public Class<PressuriserBlockEntity> getBlockEntityClass() {
        return PressuriserBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PressuriserBlockEntity> getBlockEntityType() {
        return SplittheAtom.PRESSURISER_ENTITY.get();
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (tickerLevel, pos, tickerState, be) -> {
            if (be instanceof PressuriserBlockEntity pressuriser) {
                pressuriser.serverTick();
            }
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        IBE.onRemove(state, level, pos, newState);
    }
}