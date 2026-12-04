package net.multyfora.sta.tower;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SteamEmitterBlock extends Block implements IBE<SteamEmitterBlockEntity> {

    public static final MapCodec<SteamEmitterBlock> CODEC = simpleCodec(SteamEmitterBlock::new);

    public SteamEmitterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public Class<SteamEmitterBlockEntity> getBlockEntityClass() {
        return SteamEmitterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SteamEmitterBlockEntity> getBlockEntityType() {
        return SplittheAtom.STEAM_EMITTER_ENTITY.get();
    }
}
