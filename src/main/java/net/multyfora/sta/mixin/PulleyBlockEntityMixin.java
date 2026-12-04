package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.pulley.PulleyBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.multyfora.sta.fuel.FuelGrappleBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

@Mixin(value = PulleyBlockEntity.class, remap = false)
public abstract class PulleyBlockEntityMixin {

    @WrapOperation(method = "disassemble", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
            ordinal = 0))
    private boolean sta$grappleReplacesMagnet(Level level, BlockPos pos, BlockState state, int flags,
            Operation<Boolean> original) {
        if (AllBlocks.PULLEY_MAGNET.has(state) && FuelGrappleBlock.headsPulley((PulleyBlockEntity) (Object) this)) {
            state = AllBlocks.ROPE.getDefaultState().setValue(BlockStateProperties.WATERLOGGED,
                    state.getValue(BlockStateProperties.WATERLOGGED));
        }
        return original.call(level, pos, state, flags);
    }
}
