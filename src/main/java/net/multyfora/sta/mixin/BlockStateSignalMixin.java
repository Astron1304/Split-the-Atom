package net.multyfora.sta.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.multyfora.sta.nuke.Emp;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(value = BlockBehaviour.BlockStateBase.class, remap = false)
public abstract class BlockStateSignalMixin {

    @Inject(method = "getSignal", at = @At("RETURN"), cancellable = true)
    private void sta$empSignal(BlockGetter level, BlockPos pos, Direction direction, CallbackInfoReturnable<Integer> cir) {
        sta$jam(level, pos, 0, cir);
    }

    @Inject(method = "getDirectSignal", at = @At("RETURN"), cancellable = true)
    private void sta$empDirectSignal(BlockGetter level, BlockPos pos, Direction direction,
            CallbackInfoReturnable<Integer> cir) {
        sta$jam(level, pos, 1, cir);
    }

    private void sta$jam(BlockGetter getter, BlockPos pos, int salt, CallbackInfoReturnable<Integer> cir) {
        if (Emp.active() && getter instanceof Level level && !level.isClientSide
                && ((BlockState) (Object) this).isSignalSource() && Emp.flicker(level, pos, salt)) {
            cir.setReturnValue(Emp.noise(level, pos, salt));
        }
    }
}
