package net.multyfora.sta.radiation;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public interface MovingFrame {

    AABB bounds();

    Vec3 toLocal(Vec3 world);

    @Nullable
    BlockState blockAt(BlockPos local);
}
