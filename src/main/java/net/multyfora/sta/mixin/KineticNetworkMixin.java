package net.multyfora.sta.mixin;

import java.util.Map;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.multyfora.sta.generator.GeneratorLoad;

@Mixin(value = KineticNetwork.class, remap = false)
public abstract class KineticNetworkMixin {

    @Shadow
    public Map<KineticBlockEntity, Float> members;

    @Shadow
    private float unloadedStress;

    @Shadow
    public abstract float calculateCapacity();

    @Shadow
    public abstract void updateNetwork();

    @Inject(method = "updateNetwork", at = @At("HEAD"))
    private void sta$shareGeneratorLoad(CallbackInfo ci) {
        if (GeneratorLoad.active()) {
            GeneratorLoad.rebalance(members, calculateCapacity(), unloadedStress);
        }
    }

    @Inject(method = {"updateCapacity", "updateStress"}, at = @At("HEAD"), cancellable = true)
    private void sta$balanceBeforeSync(CallbackInfo ci) {
        if (GeneratorLoad.active()) {
            ci.cancel();
            updateNetwork();
        }
    }
}
