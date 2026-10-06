package net.multyfora.sta.turbine;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class BigTurbineBlock extends SmallTurbineBlock {

    public static final MapCodec<BigTurbineBlock> CODEC = simpleCodec(BigTurbineBlock::new);
    public static final int MAX_STAGES = 1;

    public BigTurbineBlock(Properties properties) {
        super(properties);
    }

    public BigTurbineBlock() {
        super();
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        if (!context.isSecondaryUseActive() && context.getItemInHand().is(asItem())) {
            return state.getValue(STAGES) < MAX_STAGES;
        }
        return super.canBeReplaced(state, context);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState existing = context.getLevel().getBlockState(context.getClickedPos());
        if (existing.is(this)) {
            int stages = existing.getValue(STAGES);
            return existing.setValue(STAGES, Math.min(MAX_STAGES, stages + 1));
        }
        return super.getStateForPlacement(context);
    }
}
