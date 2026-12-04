package net.multyfora.sta.tower;

import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

public abstract class CoolingTowerBlock extends Block implements IBE<CoolingTowerBlockEntity> {

    public enum Part {
        SPRAY, BASIN
    }

    protected CoolingTowerBlock(Properties properties) {
        super(properties);
    }

    public abstract Part part();

    @Override
    public Class<CoolingTowerBlockEntity> getBlockEntityClass() {
        return CoolingTowerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CoolingTowerBlockEntity> getBlockEntityType() {
        return SplittheAtom.COOLING_TOWER_ENTITY.get();
    }
}
