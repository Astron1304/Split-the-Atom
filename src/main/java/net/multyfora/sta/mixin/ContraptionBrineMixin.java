package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.contraptions.Contraption;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.multyfora.sta.fluid.Brinelogging;
import net.multyfora.sta.fluid.StaFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

@Mixin(value = Contraption.class, remap = false)
public abstract class ContraptionBrineMixin {

    @WrapOperation(method = "removeBlocksFromWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean sta$leaveBrineBehind(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        if (state.is(Blocks.WATER) && Brinelogging.isLogged(level.getBlockState(pos))) {
            state = StaFluids.MINERAL_BRINE_BLOCK.get().defaultBlockState();
        }
        return original.call(level, pos, state, flags);
    }

    @WrapOperation(method = "addBlocksToWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean sta$settleIntoBrine(Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original) {
        if (Brinelogging.canLog(state) && !state.getValue(BlockStateProperties.WATERLOGGED)
                && Brinelogging.isBrineSource(level.getFluidState(pos))) {
            state = Brinelogging.log(state);
        }
        return original.call(level, pos, state, flags);
    }
}
