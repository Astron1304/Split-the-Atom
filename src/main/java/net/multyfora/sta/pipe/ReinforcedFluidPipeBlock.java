package net.multyfora.sta.pipe;

import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.mojang.serialization.MapCodec;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public class ReinforcedFluidPipeBlock extends FluidPipeBlock {

    public static final MapCodec<ReinforcedFluidPipeBlock> CODEC =
            simpleCodec(ReinforcedFluidPipeBlock::new);

    public ReinforcedFluidPipeBlock(Properties properties) {
        super(properties);
    }

    public ReinforcedFluidPipeBlock() {
        this(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.COPPER_BLOCK)
                .noOcclusion());
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (tryRemoveBracket(context))
            return InteractionResult.SUCCESS;
        return InteractionResult.PASS;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Class<FluidPipeBlockEntity> getBlockEntityClass() {
        return (Class<FluidPipeBlockEntity>) (Class<?>) ReinforcedFluidPipeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FluidPipeBlockEntity> getBlockEntityType() {
        return SplittheAtom.REINFORCED_FLUID_PIPE_ENTITY.get();
    }

    @Override
    protected MapCodec<? extends PipeBlock> codec() {
        return CODEC;
    }
}
