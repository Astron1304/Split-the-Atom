package net.multyfora.sta.tower;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CoolingTowerSprayBlock extends CoolingTowerBlock {

    public static final MapCodec<CoolingTowerSprayBlock> CODEC = simpleCodec(CoolingTowerSprayBlock::new);

    private static final VoxelShape SHAPE = Block.box(0.0D, 4.0D, 0.0D, 16.0D, 16.0D, 16.0D);

    public CoolingTowerSprayBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Part part() {
        return Part.SPRAY;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
