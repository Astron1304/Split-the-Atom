package net.multyfora.sta.tank;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class ReinforcedTankBlock extends FluidTankBlock {

    public ReinforcedTankBlock() {
        this(BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK)
                .noOcclusion()
                .isRedstoneConductor((state, level, pos) -> true));
    }

    public ReinforcedTankBlock(Properties properties) {
        super(properties, false);
    }

    @Override
    public BlockEntityType<? extends FluidTankBlockEntity> getBlockEntityType() {
        return SplittheAtom.REINFORCED_TANK_ENTITY.get();
    }
}
