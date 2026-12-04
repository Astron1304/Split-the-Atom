package net.multyfora.sta.turbine;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;

public interface TurbineComponent {

    void joinTurbine(BlockPos controller);

    void leaveTurbine();

    @Nullable
    BlockPos controllerPos();
}
