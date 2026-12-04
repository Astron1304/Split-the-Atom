package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.contraptions.pulley.AbstractPulleyRenderer;
import com.simibubi.create.content.contraptions.pulley.PulleyBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import net.createmod.catnip.render.SuperByteBuffer;
import net.multyfora.sta.fuel.FuelGrappleBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;

@Mixin(value = AbstractPulleyRenderer.class, remap = false)
public abstract class AbstractPulleyRendererMixin {

    @Shadow
    protected abstract SuperByteBuffer renderRope(KineticBlockEntity be);

    @WrapOperation(method = "renderSafe", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/contraptions/pulley/AbstractPulleyRenderer;renderAt(Lnet/minecraft/world/level/LevelAccessor;Lnet/createmod/catnip/render/SuperByteBuffer;FLnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V",
            ordinal = 0))
    private void sta$ropeInsteadOfMagnet(LevelAccessor level, SuperByteBuffer partial, float offset, BlockPos pos,
            PoseStack ms, VertexConsumer buffer, Operation<Void> original,
            @Local(argsOnly = true) KineticBlockEntity be) {
        if (!(be instanceof PulleyBlockEntity pulley) || !FuelGrappleBlock.headsPulley(pulley)) {
            original.call(level, partial, offset, pos, ms, buffer);
        } else if (offset > 0.25F) {
            original.call(level, renderRope(be), offset, pos, ms, buffer);
        }
    }
}
