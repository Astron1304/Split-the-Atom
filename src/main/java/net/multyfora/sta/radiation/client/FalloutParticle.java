package net.multyfora.sta.radiation.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class FalloutParticle extends TextureSheetParticle {

    private final boolean ash;
    private final float peakAlpha;
    private final float phase;
    private final float flutter;
    private final double windX;
    private final double windZ;
    private int grounded;

    protected FalloutParticle(ClientLevel level, double x, double y, double z, double windX, double windZ,
            boolean ash, SpriteSet sprites) {
        super(level, x, y, z);
        this.ash = ash;
        this.windX = windX;
        this.windZ = windZ;
        this.phase = random.nextFloat() * Mth.TWO_PI;
        this.flutter = 0.6F + random.nextFloat() * 0.8F;
        pickSprite(sprites);
        if (ash) {
            float shade = 0.36F + random.nextFloat() * 0.26F;
            setColor(shade * 1.02F, shade, shade * 0.95F);
            quadSize = 0.07F + random.nextFloat() * 0.06F;
            lifetime = 160 + random.nextInt(120);
            peakAlpha = 0.85F + random.nextFloat() * 0.15F;
            gravity = 0.0F;
            yd = -0.035D - random.nextDouble() * 0.03D;
            roll = random.nextFloat() * Mth.TWO_PI;
            oRoll = roll;
        } else {
            float shade = 0.7F + random.nextFloat() * 0.18F;
            setColor(shade, shade * 0.97F, shade * 0.86F);
            quadSize = 0.026F + random.nextFloat() * 0.03F;
            lifetime = 90 + random.nextInt(110);
            peakAlpha = 0.45F + random.nextFloat() * 0.35F;
            gravity = 0.0F;
            yd = (random.nextDouble() - 0.4D) * 0.004D;
        }
        xd = windX + (random.nextDouble() - 0.5D) * 0.004D;
        zd = windZ + (random.nextDouble() - 0.5D) * 0.004D;
        alpha = 0.0F;
        hasPhysics = true;
        friction = 1.0F;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        float life = (float) age / lifetime;
        float fadeIn = Mth.clamp(age / 20.0F, 0.0F, 1.0F);
        float fadeOut = Mth.clamp((1.0F - life) * 5.0F, 0.0F, 1.0F);
        alpha = peakAlpha * fadeIn * fadeOut;
        float t = age * 0.08F * flutter + phase;
        if (ash) {
            if (onGround) {
                grounded++;
                xd = 0.0D;
                zd = 0.0D;
                yd = 0.0D;
                if (grounded > 40) {
                    alpha *= Mth.clamp(1.0F - (grounded - 40) / 40.0F, 0.0F, 1.0F);
                    if (grounded > 80) {
                        remove();
                    }
                }
            } else {
                xd = windX + Mth.sin(t) * 0.012D;
                zd = windZ + Mth.cos(t * 0.77F) * 0.012D;
                yd = Math.max(yd - 0.0008D, -0.075D);
                roll += Mth.sin(t * 1.3F) * 0.09F;
            }
        } else {
            xd = windX * 0.6D + Mth.sin(t) * 0.0025D;
            zd = windZ * 0.6D + Mth.cos(t * 0.83F) * 0.0025D;
            yd += Mth.sin(t * 0.61F) * 0.00012D;
            yd = Mth.clamp(yd, -0.006D, 0.006D);
            float glint = Mth.sin(t * 2.9F);
            if (glint > 0.97F) {
                alpha = Math.min(1.0F, alpha * 1.6F);
            }
        }
        move(xd, yd, zd);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @OnlyIn(Dist.CLIENT)
    public static class DustProvider implements ParticleProvider<SimpleParticleType> {

        private final SpriteSet sprites;

        public DustProvider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double dx, double dy, double dz) {
            return new FalloutParticle(level, x, y, z, dx, dz, false, sprites);
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static class AshProvider implements ParticleProvider<SimpleParticleType> {

        private final SpriteSet sprites;

        public AshProvider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double dx, double dy, double dz) {
            return new FalloutParticle(level, x, y, z, dx, dz, true, sprites);
        }
    }
}
