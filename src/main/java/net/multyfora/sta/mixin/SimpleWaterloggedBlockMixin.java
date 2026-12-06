package net.multyfora.sta.mixin;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.multyfora.sta.fluid.Brinelogging;
import net.multyfora.sta.fluid.StaFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

@Mixin(value = SimpleWaterloggedBlock.class, remap = false)
public interface SimpleWaterloggedBlockMixin {

    @Inject(method = "canPlaceLiquid", at = @At("HEAD"), cancellable = true)
    private void sta$canPlaceBrine(@Nullable Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid,
            CallbackInfoReturnable<Boolean> cir) {
        if (Brinelogging.isBrine(fluid)) {
            cir.setReturnValue(Brinelogging.canLog(state));
        }
    }

    @Inject(method = "placeLiquid", at = @At("HEAD"), cancellable = true)
    private void sta$placeBrine(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState,
            CallbackInfoReturnable<Boolean> cir) {
        if (!Brinelogging.isBrine(fluidState.getType())) {
            return;
        }
        if (!Brinelogging.canLog(state) || state.getValue(BlockStateProperties.WATERLOGGED)) {
            cir.setReturnValue(false);
            return;
        }
        if (!level.isClientSide()) {
            level.setBlock(pos, Brinelogging.log(state), 3);
            level.scheduleTick(pos, fluidState.getType(), fluidState.getType().getTickDelay(level));
        }
        cir.setReturnValue(true);
    }

    @Inject(method = "pickupBlock", at = @At("HEAD"), cancellable = true)
    private void sta$pickupBrine(@Nullable Player player, LevelAccessor level, BlockPos pos, BlockState state,
            CallbackInfoReturnable<ItemStack> cir) {
        if (!Brinelogging.isLogged(state)) {
            return;
        }
        level.setBlock(pos, Brinelogging.unlog(state), 3);
        if (!state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
        cir.setReturnValue(new ItemStack(StaFluids.MINERAL_BRINE_BUCKET.get()));
    }
}
