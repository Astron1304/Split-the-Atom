package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.ContraptionCollider;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.multyfora.sta.reactor.ControlRodBlock;
import net.multyfora.sta.reactor.ControlRodGuideBlock;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

@Mixin(value = ContraptionCollider.class, remap = false)
public abstract class ContraptionColliderMixin {

    @WrapOperation(method = "isCollidingWithWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;canBeReplaced()Z"))
    private static boolean sta$rodsSlideThroughGuides(BlockState collided, Operation<Boolean> original,
            @Local StructureBlockInfo moving) {
        if (original.call(collided)) {
            return true;
        }
        return moving != null && moving.state().getBlock() instanceof ControlRodBlock
                && ControlRodGuideBlock.acceptsRod(collided);
    }
}
