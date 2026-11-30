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
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class IonizedAirParticle extends TextureSheetParticle {

    static final ParticleRenderType ADDITIVE_SHEET = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textureManager) {
            RenderSystem.setShader(GameRenderer::getParticleShader);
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
            return "STA_ADDITIVE_SHEET";
        }
    };

    private final float baseSize;
    private final float peak;

    IonizedAirParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
            SpriteSet sprites) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D);
        this.xd = xd * 0.2D + (random.nextDouble() - 0.5D) * 0.01D;
        this.yd = 0.18D + random.nextDouble() * 0.22D + yd;
        this.zd = zd * 0.2D + (random.nextDouble() - 0.5D) * 0.01D;
        this.gravity = 0.0F;
        this.friction = 0.99F;
        this.hasPhysics = false;
        this.lifetime = 50 + random.nextInt(40);
        this.baseSize = 0.9F + random.nextFloat() * 1.3F;
        this.quadSize = baseSize;
        this.peak = 0.10F + random.nextFloat() * 0.08F;
        this.roll = random.nextFloat() * Mth.TWO_PI;
        this.oRoll = roll;
        float tint = random.nextFloat();
        this.rCol = 0.42F + tint * 0.25F;
        this.gCol = 0.55F + tint * 0.25F;
        this.bCol = 1.0F;
        this.alpha = 0.0F;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        float life = (float) age / lifetime;
        float in = Math.min(1.0F, life * 5.0F);
        float out = 1.0F - life * life;
        alpha = peak * in * out;
        oRoll = roll;
        roll += 0.01F;
    }

    @Override
    public float getQuadSize(float partialTick) {
        float life = Mth.clamp((age + partialTick) / lifetime, 0.0F, 1.0F);
        return baseSize * (0.7F + 0.8F * life);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ADDITIVE_SHEET;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double xd, double yd, double zd) {
            return new IonizedAirParticle(level, x, y, z, xd, yd, zd, sprites);
        }
    }
}
