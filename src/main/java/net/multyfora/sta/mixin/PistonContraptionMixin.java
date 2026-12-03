package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock;
import com.simibubi.create.content.contraptions.piston.PistonContraption;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.multyfora.sta.fuel.FuelGrappleBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

@Mixin(value = PistonContraption.class, remap = false)
public abstract class PistonContraptionMixin {

    @WrapOperation(method = "collectExtensions", at = @At(value = "NEW",
            target = "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate$StructureBlockInfo;"))
    private StructureBlockInfo sta$grappleReplacesHead(BlockPos at, BlockState state, CompoundTag nbt,
            Operation<StructureBlockInfo> original, @Local(argsOnly = true) Level level,
            @Local(argsOnly = true) BlockPos piston, @Local(argsOnly = true) Direction direction) {
        if (MechanicalPistonBlock.isPistonHead(state) && FuelGrappleBlock.headsPiston(level, piston)) {
            state = AllBlocks.PISTON_EXTENSION_POLE.getDefaultState().setValue(BlockStateProperties.FACING, direction);
        }
        return original.call(at, state, nbt);
    }

    @WrapOperation(method = "collectExtensions", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/contraptions/piston/MechanicalPistonBlock;isStickyPiston(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean sta$grappleHoldsOnExtend(BlockState state, Operation<Boolean> original,
            @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos piston) {
        return original.call(state) || FuelGrappleBlock.headsPiston(level, piston);
    }

    @WrapOperation(method = "addToInitialFrontier", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/contraptions/piston/MechanicalPistonBlock;isStickyPiston(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean sta$grappleHoldsOnRetract(BlockState state, Operation<Boolean> original,
            @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos anchor) {
        if (original.call(state)) {
            return true;
        }
        return MechanicalPistonBlock.isPiston(state) && FuelGrappleBlock.headsPiston(level,
                anchor.relative(state.getValue(BlockStateProperties.FACING).getOpposite()));
    }
}
