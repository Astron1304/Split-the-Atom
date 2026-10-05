package net.multyfora.sta.turbine;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.multyfora.sta.SplittheAtom;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class SmallTurbineBlockEntity extends KineticBlockEntity {

    public SmallTurbineBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.SMALL_TURBINE_ENTITY.get(), pos, state);
    }

    public SmallTurbineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2.0D);
    }
}
