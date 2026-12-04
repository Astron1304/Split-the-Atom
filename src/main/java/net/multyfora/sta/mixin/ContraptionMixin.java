package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.Contraption;

import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.reactor.ControlRodBlock;
import net.multyfora.sta.reactor.ControlRodGuideBlock;
import net.multyfora.sta.vat.VatLid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

@Mixin(value = Contraption.class, remap = false)
public abstract class ContraptionMixin {

    @WrapOperation(method = "moveBlock", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/contraptions/Contraption;capture(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lorg/apache/commons/lang3/tuple/Pair;"))
    private Pair<StructureBlockInfo, BlockEntity> sta$captureGuidedRod(Contraption contraption, Level level, BlockPos pos,
            Operation<Pair<StructureBlockInfo, BlockEntity>> original) {
        boolean lifting = VatLid.lifting(contraption, level, pos);
        if (ControlRodGuideBlock.holdsRod(level.getBlockState(pos)) && !lifting) {
            BlockState rod = ControlRodBlock.connect(SplittheAtom.CONTROL_ROD.get().defaultBlockState(), level, pos);
            return Pair.of(new StructureBlockInfo(pos, rod, null), null);
        }
        Pair<StructureBlockInfo, BlockEntity> captured = original.call(contraption, level, pos);
        if (lifting) {
            VatLid.markLifted(level, pos, captured.getKey().nbt());
        }
        return captured;
    }

    @WrapOperation(method = "moveBlock", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/api/contraption/BlockMovementChecks;isMovementNecessary(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean sta$liftEmptyGuides(BlockState state, Level level, BlockPos pos, Operation<Boolean> original) {
        return original.call(state, level, pos) || VatLid.lifting((Contraption) (Object) this, level, pos);
    }

    @WrapOperation(method = "moveBlock", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/api/contraption/BlockMovementChecks;isBlockAttachedTowards(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private boolean sta$liftWholeLid(BlockState neighbourState, Level level, BlockPos neighbour, Direction towards,
            Operation<Boolean> original, @Local(ordinal = 0) BlockPos pos) {
        Boolean lid = VatLid.attached((Contraption) (Object) this, level, pos, neighbour, neighbourState);
        return lid != null ? lid : original.call(neighbourState, level, neighbour, towards);
    }

    @WrapOperation(method = "addBlocksToWorld", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/contraptions/Contraption;customBlockPlacement(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean sta$seatRodInGuide(Contraption contraption, LevelAccessor level, BlockPos pos, BlockState state,
            Operation<Boolean> original) {
        if (original.call(contraption, level, pos, state)) {
            return true;
        }
        BlockState there = level.getBlockState(pos);
        if (state.getBlock() instanceof ControlRodBlock && ControlRodGuideBlock.acceptsRod(there)) {
            level.setBlock(pos, ControlRodGuideBlock.rodPlaced(there), Block.UPDATE_ALL);
            return true;
        }
        return false;
    }

    @WrapOperation(method = "removeBlocksFromWorld", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/contraptions/Contraption;customBlockRemoval(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean sta$drawRodFromGuide(Contraption contraption, LevelAccessor level, BlockPos pos, BlockState state,
            Operation<Boolean> original) {
        if (original.call(contraption, level, pos, state)) {
            return true;
        }
        BlockState there = level.getBlockState(pos);
        if (state.getBlock() instanceof ControlRodBlock && ControlRodGuideBlock.holdsRod(there)) {
            level.setBlock(pos, ControlRodGuideBlock.rodTaken(there), Block.UPDATE_ALL);
            return true;
        }
        return false;
    }
}
