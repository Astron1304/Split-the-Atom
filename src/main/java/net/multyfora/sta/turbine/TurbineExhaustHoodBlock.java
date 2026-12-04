package net.multyfora.sta.turbine;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;

public class TurbineExhaustHoodBlock extends TurbineShaftBlock implements IBE<TurbineGeneratorBlockEntity> {

    public TurbineExhaustHoodBlock(Properties properties) {
        super(TurbinePart.EXHAUST_HOOD, properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(TurbineExhaustHoodBlock::new);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
            Player player) {
        return SplittheAtom.STEEL_CASING_ITEM.toStack();
    }

    @Override
    public Class<TurbineGeneratorBlockEntity> getBlockEntityClass() {
        return TurbineGeneratorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TurbineGeneratorBlockEntity> getBlockEntityType() {
        return SplittheAtom.TURBINE_GENERATOR_ENTITY.get();
    }
}
