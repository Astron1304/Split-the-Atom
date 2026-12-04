package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.transfer.FluidDrainingBehaviour;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.multyfora.sta.fluid.Brinelogging;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

@Mixin(value = FluidDrainingBehaviour.class, remap = false)
public abstract class FluidDrainingBehaviourBrineMixin {

    @ModifyExpressionValue(method = "pullNext", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/level/material/Fluids;WATER:Lnet/minecraft/world/level/material/FlowingFluid;"))
    private FlowingFluid sta$drainBrine(FlowingFluid original, @Local(ordinal = 0) BlockState blockState) {
        return Brinelogging.isLogged(blockState) && blockState.getFluidState().getType() instanceof FlowingFluid brine
                ? brine : original;
    }
}
