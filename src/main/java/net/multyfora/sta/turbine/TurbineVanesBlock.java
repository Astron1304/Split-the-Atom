package net.multyfora.sta.turbine;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class TurbineVanesBlock extends TurbineShaftBlock implements IBE<TurbineRotorBlockEntity> {

    public TurbineVanesBlock(TurbinePart part, Properties properties) {
        super(part, properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new TurbineVanesBlock(part(), properties));
    }

    @Override
    public Class<TurbineRotorBlockEntity> getBlockEntityClass() {
        return TurbineRotorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TurbineRotorBlockEntity> getBlockEntityType() {
        return SplittheAtom.TURBINE_ROTOR_ENTITY.get();
    }
}
