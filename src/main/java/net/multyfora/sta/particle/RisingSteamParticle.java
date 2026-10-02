package net.multyfora.sta.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class RisingSteamParticle extends TextureSheetParticle {

    private static final double LIFT = 0.05D;
    private static final float GRAVITY = -0.14F;

    private final SpriteSet sprites;

    RisingSteamParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
            SpriteSet sprites) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D);
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd + LIFT;
        this.zd = zd;
        this.quadSize = 0.04F + level.random.nextFloat() * 0.04F;
        this.gravity = GRAVITY;
        this.friction = 0.92F;
        this.lifetime = 22 + level.random.nextInt(14);
        this.rCol = 0.85F;
        this.gCol = 0.88F;
        this.bCol = 0.92F;
        this.pickSprite(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(sprites);
    }

    @Override
    public float getQuadSize(float scaleFactor) {
        float age = (float) this.age / (float) this.lifetime;
        float fade = Math.min(1.0F, age * 5.0F) * (1.0F - age);
        return this.quadSize * fade;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double xd, double yd, double zd) {
            return new RisingSteamParticle(level, x, y, z, xd, yd, zd, sprites);
        }
    }
}
