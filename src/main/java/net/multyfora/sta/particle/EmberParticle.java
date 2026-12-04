package net.multyfora.sta.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class EmberParticle extends Particle {

    private static final double TRAIL = 2.2D;

    private final float width;
    private final float heat;
    private final float flicker;

    EmberParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        super(level, x, y, z);
        xd = dx + (random.nextDouble() - 0.5D) * 0.02D;
        yd = dy + random.nextDouble() * 0.03D;
        zd = dz + (random.nextDouble() - 0.5D) * 0.02D;
        gravity = 0.35F + random.nextFloat() * 0.3F;
        friction = 0.975F;
        lifetime = 25 + random.nextInt(50);
        hasPhysics = true;
        width = 0.035F + random.nextFloat() * 0.045F;
        heat = 0.75F + random.nextFloat() * 0.25F;
        flicker = random.nextFloat() * 10.0F;
        setSize(0.03F, 0.03F);
    }

    @Override
    public void tick() {
        double fall = yd;
        super.tick();
        if (onGround && fall < -0.04D) {
            yd = -fall * 0.25D;
            xd *= 0.5D;
            zd *= 0.5D;
            onGround = false;
        }
        xd += (random.nextDouble() - 0.5D) * 0.006D;
        zd += (random.nextDouble() - 0.5D) * 0.006D;
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        Vec3 eye = camera.getPosition();
        Vec3 head = new Vec3(Mth.lerp(partialTicks, xo, x), Mth.lerp(partialTicks, yo, y),
                Mth.lerp(partialTicks, zo, z));
        Vec3 motion = new Vec3(x - xo, y - yo, z - zo);
        if (motion.lengthSqr() < 1.0E-4D) {
            motion = new Vec3(0.0D, 0.01D, 0.0D);
        }
        Vec3 tail = head.subtract(motion.scale(TRAIL));
        float life = Mth.clamp((age + partialTicks) / lifetime, 0.0F, 1.0F);
        float temperature = heat * (1.0F - life * 0.85F);
        float twinkle = 0.75F + 0.25F * Mth.sin((age + partialTicks) * 1.7F + flicker);
        float fade = Mth.clamp((1.0F - life) * 1.6F, 0.0F, 1.0F) * twinkle;
        float green = Mth.clamp(temperature * temperature * 0.95F, 0.12F, 0.92F);
        float blue = Mth.clamp((temperature - 0.7F) * 1.6F, 0.02F, 0.55F);
        ElectricRenderTypes.ribbon(buffer, eye, tail, head, width * 4.0F, 1.0F, green * 0.55F, blue * 0.3F,
                0.22F * fade);
        ElectricRenderTypes.ribbon(buffer, eye, tail, head, width, 1.0F, green, blue, fade);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ElectricRenderTypes.GLOW;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double dx, double dy, double dz) {
            return new EmberParticle(level, x, y, z, dx, dy, dz);
        }
    }
}
