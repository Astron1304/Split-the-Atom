package net.multyfora.sta.tank;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class ReinforcedTankBlock extends FluidTankBlock {

    public static final EnumProperty<TankWindowPane> PANE = EnumProperty.create("pane", TankWindowPane.class);

    public ReinforcedTankBlock() {
        this(BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK)
                .noOcclusion()
                .isRedstoneConductor((state, level, pos) -> true));
    }

    public ReinforcedTankBlock(Properties properties) {
        super(properties, false);
        registerDefaultState(defaultBlockState().setValue(PANE, TankWindowPane.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PANE);
    }

    @Override
    public BlockEntityType<? extends FluidTankBlockEntity> getBlockEntityType() {
        return SplittheAtom.REINFORCED_TANK_ENTITY.get();
    }
}
