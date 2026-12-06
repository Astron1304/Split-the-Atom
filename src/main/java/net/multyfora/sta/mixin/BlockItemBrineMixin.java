package net.multyfora.sta.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.multyfora.sta.fluid.Brinelogging;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

@Mixin(value = BlockItem.class, remap = false)
public abstract class BlockItemBrineMixin {

    @Inject(method = "getPlacementState", at = @At("RETURN"), cancellable = true)
    private void sta$placeIntoBrine(BlockPlaceContext context, CallbackInfoReturnable<BlockState> cir) {
        BlockState state = cir.getReturnValue();
        if (state != null && Brinelogging.canLog(state) && !state.getValue(BlockStateProperties.WATERLOGGED)
                && Brinelogging.isBrineSource(context.getLevel().getFluidState(context.getClickedPos()))) {
            cir.setReturnValue(Brinelogging.log(state));
        }
    }
}
