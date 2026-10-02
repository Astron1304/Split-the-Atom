package net.multyfora.sta.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.particle.RiserParticle;

import com.simibubi.create.content.fluids.particle.FluidStackParticle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.neoforge.fluids.FluidStack;

@Mixin(FluidStackParticle.class)
public abstract class FluidStackParticleMixin {

    @Inject(method = "<init>", at = @At("RETURN"))
    private void sta$makeSteamRise(ClientLevel level, FluidStack fluid, double x, double y, double z,
            double vx, double vy, double vz, CallbackInfo ci) {
        if (fluid == null || !fluid.is(StaFluids.STEAM.get())) {
            return;
        }
        ((RiserParticle) (Object) this).sta$rise();
    }
}
