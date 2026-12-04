package net.multyfora.sta.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.multyfora.sta.fluid.Brinelogging;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

@Mixin(value = StateHolder.class, remap = false)
public abstract class StateHolderBrineMixin {

    @Inject(method = {"setValue", "trySetValue"}, at = @At("RETURN"), cancellable = true)
    private void sta$drainClearsBrine(Property<?> property, Comparable<?> value, CallbackInfoReturnable<Object> cir) {
        if (property == BlockStateProperties.WATERLOGGED && Boolean.FALSE.equals(value)
                && cir.getReturnValue() instanceof BlockState state
                && state.hasProperty(Brinelogging.BRINELOGGED) && state.getValue(Brinelogging.BRINELOGGED)) {
            cir.setReturnValue(state.setValue(Brinelogging.BRINELOGGED, false));
        }
    }
}
