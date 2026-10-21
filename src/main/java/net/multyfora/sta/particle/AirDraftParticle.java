package net.multyfora.sta.particle;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.particles.SimpleParticleType;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class AirDraftParticle extends TextureSheetParticle {

    private static final float PEAK_OUT = 0.09F;
    private static final float PEAK_IN = 0.06F;

    static final ParticleRenderType AIR = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textureManager) {
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            RenderSystem.depthMask(false);
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }

        @Override
        public boolean isTranslucent() {
            return true;
        }

        @Override
        public String toString() {
            return "STA_AIR_DRAFT";
        }
    };
    private static final double INFLOW_PULL = 1.16D;
    private static final double INFLOW_MAX_SPEED = 0.09D;

    private final boolean inflow;
    private final float peak;
    private final float tint;

    AirDraftParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
            SpriteSet sprites, boolean inflow) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D);
        this.inflow = inflow;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.hasPhysics = false;
        this.gravity = inflow ? 0.0F : -0.004F;
        this.friction = inflow ? 1.0F : 0.78F;
        this.lifetime = inflow ? 6 + level.random.nextInt(4) : 9 + level.random.nextInt(7);
        this.quadSize = (inflow ? 0.035F : 0.045F) + level.random.nextFloat() * 0.035F;
        this.roll = level.random.nextFloat() * 6.2832F;
        this.oRoll = this.roll;
        this.tint = 0.96F + level.random.nextFloat() * 0.04F;
        this.peak = (inflow ? PEAK_IN : PEAK_OUT) * (0.6F + level.random.nextFloat() * 0.4F);
        shade(0.0F);
        this.pickSprite(sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return AIR;
    }

    @Override
    public void tick() {
        if (inflow) {
            double speed = Math.sqrt(xd * xd + yd * yd + zd * zd);
            double scale = speed * INFLOW_PULL > INFLOW_MAX_SPEED ? INFLOW_MAX_SPEED / speed : INFLOW_PULL;
            xd *= scale;
            yd *= scale;
            zd *= scale;
        }
        super.tick();
        float t = (float) age / lifetime;
        float envelope = inflow
                ? Math.min(1.0F, t * 4.0F) * (1.0F - t)
                : Math.min(1.0F, t * 6.0F) * (1.0F - t) * (1.0F - t);
        shade(peak * envelope);
        oRoll = roll;
        roll += inflow ? 0.02F : 0.05F * (1.0F - t);
    }

    private void shade(float intensity) {
        rCol = intensity * tint;
        gCol = intensity * tint;
        bCol = intensity;
        alpha = 1.0F;
    }

    @Override
    public float getQuadSize(float partialTick) {
        float t = ((float) age + partialTick) / lifetime;
        return quadSize * (inflow ? 1.15F - 0.6F * t : 0.8F + 1.3F * t);
    }

    public record OutProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double xd, double yd, double zd) {
            return new AirDraftParticle(level, x, y, z, xd, yd, zd, sprites, false);
        }
    }

    public record InProvider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double xd, double yd, double zd) {
            return new AirDraftParticle(level, x, y, z, xd, yd, zd, sprites, true);
        }
    }
}
