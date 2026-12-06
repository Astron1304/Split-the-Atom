package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.multyfora.sta.fluid.Brinelogging;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

@Mixin(value = ServerLevel.class, remap = false)
public abstract class ServerLevelBrineMixin {

    @WrapOperation(method = "tickFluid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/world/level/material/Fluid;)Z"))
    private boolean sta$waterTickRunsBrine(FluidState fluidState, Fluid fluid, Operation<Boolean> original) {
        return original.call(fluidState, fluid)
                || fluid.isSame(Fluids.WATER) && Brinelogging.isBrineSource(fluidState);
    }
}
