package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.contraptions.pulley.AbstractPulleyVisual;
import com.simibubi.create.content.contraptions.pulley.PulleyBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.engine_room.flywheel.api.instance.Instancer;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import net.multyfora.sta.fuel.FuelGrappleBlock;

@Mixin(value = AbstractPulleyVisual.class, remap = false)
public abstract class AbstractPulleyVisualMixin {

    @Shadow
    private float offset;

    @Shadow
    protected abstract Instancer<TransformedInstance> getRopeModel();

    private boolean sta$grappleHead() {
        return ((BlockEntityVisualAccessor) this).sta$blockEntity() instanceof PulleyBlockEntity pulley
                && FuelGrappleBlock.headsPulley(pulley);
    }

    @Inject(method = "magnetInstancer", at = @At("HEAD"), cancellable = true)
    private void sta$ropeInsteadOfMagnet(CallbackInfoReturnable<Instancer<TransformedInstance>> cir) {
        if (offset > 0.25F && sta$grappleHead()) {
            cir.setReturnValue(getRopeModel());
        }
    }

    @WrapOperation(method = "animate", at = @At(value = "INVOKE",
            target = "Ldev/engine_room/flywheel/lib/instance/TransformedInstance;setVisible(Z)V"))
    private void sta$hideTuckedMagnet(TransformedInstance magnet, boolean visible, Operation<Void> original) {
        original.call(magnet, visible && !(offset <= 0.25F && sta$grappleHead()));
    }
}
