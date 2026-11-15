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
public class ElectricSparkParticle extends Particle {

    private static final float WIDTH = 0.03F;
    private static final double TRAIL = 1.6D;

    ElectricSparkParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        super(level, x, y, z);
        xd = dx;
        yd = dy;
        zd = dz;
        gravity = 0.9F;
        friction = 0.96F;
        lifetime = 7 + random.nextInt(12);
        hasPhysics = true;
        setSize(0.02F, 0.02F);
    }

    @Override
    public void tick() {
        double fall = yd;
        super.tick();
        if (onGround && fall < -0.05D) {
            yd = -fall * 0.35D;
            onGround = false;
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        Vec3 eye = camera.getPosition();
        Vec3 head = new Vec3(Mth.lerp(partialTicks, xo, x), Mth.lerp(partialTicks, yo, y),
                Mth.lerp(partialTicks, zo, z));
        Vec3 motion = new Vec3(x - xo, y - yo, z - zo);
        if (motion.lengthSqr() < 4.0E-4D) {
            motion = new Vec3(0.0D, 0.02D, 0.0D);
        }
        Vec3 tail = head.subtract(motion.scale(TRAIL));
        float life = (age + partialTicks) / lifetime;
        float fade = Mth.clamp(1.0F - life, 0.0F, 1.0F);
        float green = Mth.lerp(life, 0.96F, 0.55F);
        float blue = Mth.clamp(1.0F - life * 2.2F, 0.12F, 1.0F);
        ElectricRenderTypes.ribbon(buffer, eye, tail, head, WIDTH * 3.0F, 1.0F, green * 0.8F, blue * 0.5F,
                0.3F * fade);
        ElectricRenderTypes.ribbon(buffer, eye, tail, head, WIDTH, 1.0F, green, blue, fade);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ElectricRenderTypes.GLOW;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double dx, double dy, double dz) {
            return new ElectricSparkParticle(level, x, y, z, dx, dy, dz);
        }
    }
}
