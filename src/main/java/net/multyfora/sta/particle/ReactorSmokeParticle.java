package net.multyfora.sta.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ReactorSmokeParticle extends TextureSheetParticle {

    private static final float WIND_X = 0.012F;
    private static final float WIND_Z = 0.004F;

    private final SpriteSet sprites;
    private final float glow;
    private final float baseSize;
    private final float shade;
    private final float lift;

    ReactorSmokeParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
            ReactorSmokeOptions options, SpriteSet sprites) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D);
        this.sprites = sprites;
        this.glow = Mth.clamp(options.glow(), 0.0F, 1.0F);
        this.lift = Math.max(0.0F, options.lift());
        float scale = Math.max(0.2F, options.scale());
        this.baseSize = scale * (0.55F + random.nextFloat() * 0.45F);
        this.quadSize = baseSize;
        this.xd = xd + (random.nextDouble() - 0.5D) * 0.03D * scale;
        this.yd = yd + (0.08D + random.nextDouble() * 0.08D) * lift;
        this.zd = zd + (random.nextDouble() - 0.5D) * 0.03D * scale;
        this.gravity = -0.06F * lift;
        this.friction = 0.96F;
        this.hasPhysics = false;
        this.lifetime = (int) ((120 + random.nextInt(120)) * Mth.clamp(0.6F + scale * 0.25F, 0.6F, 2.2F));
        this.roll = random.nextFloat() * Mth.TWO_PI;
        this.oRoll = roll;
        this.shade = 0.10F + random.nextFloat() * 0.10F;
        this.alpha = 0.0F;
        pickSprite(sprites);
        colour(0.0F);
    }

    private void colour(float life) {
        float lit = lit(life);
        float grey = shade + life * 0.22F;
        float mix = lit * 0.7F;
        rCol = Mth.lerp(mix, grey * 1.04F, 0.95F);
        gCol = Mth.lerp(mix, grey, 0.38F + 0.2F * lit);
        bCol = Mth.lerp(mix, grey * 0.93F, 0.16F);
    }

    private float lit(float life) {
        return glow * (float) Math.pow(Math.max(0.0F, 1.0F - life * 2.5F), 1.3D);
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) {
            return;
        }
        float life = (float) age / lifetime;
        xd += WIND_X * 0.04D * Math.min(1.0F, life * 3.0F);
        zd += WIND_Z * 0.04D * Math.min(1.0F, life * 3.0F);
        oRoll = roll;
        roll += (1.0F - life) * 0.006F * (random.nextBoolean() ? 1.0F : 0.6F);
        setSpriteFromAge(sprites);
        colour(life);
        float in = Math.min(1.0F, life * 10.0F);
        float out = 1.0F - (float) Math.pow(life, 2.5D);
        alpha = Mth.clamp(in * out * (0.9F + glow * 0.1F), 0.0F, 1.0F);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float life = Mth.clamp((age + partialTick) / lifetime, 0.0F, 1.0F);
        return baseSize * (1.0F + 3.2F * (float) Math.sqrt(life));
    }

    @Override
    protected int getLightColor(float partialTick) {
        float lit = lit((age + partialTick) / lifetime);
        int base = super.getLightColor(partialTick);
        if (lit <= 0.02F) {
            return base;
        }
        int level = Math.min(15, (int) (lit * 20.0F));
        int block = Math.max(base & 0xFFFF, level << 4);
        int sky = Math.max(base >>> 16, level << 4);
        return block | sky << 16;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<ReactorSmokeOptions> {

        @Override
        public Particle createParticle(ReactorSmokeOptions options, ClientLevel level, double x, double y, double z,
                double xd, double yd, double zd) {
            return new ReactorSmokeParticle(level, x, y, z, xd, yd, zd, options, sprites);
        }
    }
}
