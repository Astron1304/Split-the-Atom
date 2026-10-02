package net.multyfora.sta.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import net.multyfora.sta.particle.RiserParticle;

import net.minecraft.client.particle.Particle;

@Mixin(Particle.class)
public abstract class ParticleRiseMixin implements RiserParticle {

    private static final float RISE_GRAVITY = -0.12F;
    private static final double RISE_LIFT = 0.045D;

    @Shadow
    protected float gravity;

    @Shadow
    protected double yd;

    @Override
    public void sta$rise() {
        this.gravity = RISE_GRAVITY;
        this.yd = Math.abs(this.yd) + RISE_LIFT;
    }
}
