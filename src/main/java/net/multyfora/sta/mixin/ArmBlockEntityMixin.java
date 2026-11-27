package net.multyfora.sta.mixin;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.multyfora.sta.nuke.Emp;

@Mixin(value = ArmBlockEntity.class, remap = false)
public abstract class ArmBlockEntityMixin {

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/mechanicalArm/ArmBlockEntity;initInteractionPoints()V"),
            cancellable = true)
    private void sta$empStall(CallbackInfo ci) {
        ArmBlockEntity arm = (ArmBlockEntity) (Object) this;
        if (Emp.active() && arm.getLevel() != null && Emp.flicker(arm.getLevel(), arm.getBlockPos(), 7)) {
            ci.cancel();
        }
    }
}
