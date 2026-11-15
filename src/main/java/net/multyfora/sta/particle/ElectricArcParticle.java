package net.multyfora.sta.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ElectricArcParticle extends Particle {

    private static final float CORE_WIDTH = 0.022F;
    private static final float GLOW_WIDTH = 0.085F;
    private static final float HALO_WIDTH = 0.2F;
    private static final double JITTER = 0.16D;

    private final Vec3 from;
    private final Vec3 reach;
    private final long seed;

    ElectricArcParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        super(level, x, y, z);
        from = new Vec3(x, y, z);
        reach = new Vec3(dx, dy, dz);
        seed = random.nextLong();
        lifetime = 3 + random.nextInt(4);
        hasPhysics = false;
        setBoundingBox(new AABB(from, from.add(reach)).inflate(0.3D));
    }

    @Override
    public void tick() {
        if (age++ >= lifetime) {
            remove();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        Vec3 eye = camera.getPosition();
        RandomSource shape = RandomSource.create(seed + age * 7919L);
        float life = (age + partialTicks) / (lifetime + 1.0F);
        float fade = Mth.clamp(1.0F - life * life, 0.0F, 1.0F);
        float flicker = 0.7F + shape.nextFloat() * 0.3F;
        bolt(buffer, eye, shape, from, from.add(reach), fade * flicker, 1.0F, true);
        flare(buffer, eye, from, fade * flicker);
    }

    private void bolt(VertexConsumer buffer, Vec3 eye, RandomSource shape, Vec3 start, Vec3 end, float strength,
            float scale, boolean fork) {
        Vec3 span = end.subtract(start);
        double length = span.length();
        if (length < 1.0E-4D) {
            return;
        }
        int steps = Mth.clamp((int) Math.ceil(length * 7.0D), 3, 14);
        Vec3 axis = span.scale(1.0D / length);
        Vec3 sideA = axis.cross(Math.abs(axis.y) < 0.9D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D))
                .normalize();
        Vec3 sideB = axis.cross(sideA);
        Vec3 previous = start;
        int forkAt = fork ? 1 + shape.nextInt(steps - 1) : -1;
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            double swing = Math.sin(t * Math.PI) * Math.min(length, 1.2D) * JITTER * scale;
            Vec3 point = start.add(span.scale(t));
            if (i < steps) {
                point = point.add(sideA.scale((shape.nextDouble() * 2.0D - 1.0D) * swing))
                        .add(sideB.scale((shape.nextDouble() * 2.0D - 1.0D) * swing))
                        .add(axis.scale((shape.nextDouble() - 0.5D) * length / steps * 0.6D));
            }
            segment(buffer, eye, previous, point, strength, scale);
            if (i == forkAt) {
                Vec3 twig = axis.scale(0.4D).add(sideA.scale(shape.nextDouble() - 0.5D))
                        .add(sideB.scale(shape.nextDouble() - 0.5D)).normalize()
                        .scale(length * (0.25D + shape.nextDouble() * 0.3D));
                bolt(buffer, eye, shape, point, point.add(twig), strength * 0.7F, scale * 0.7F, false);
            }
            previous = point;
        }
    }

    private static void segment(VertexConsumer buffer, Vec3 eye, Vec3 a, Vec3 b, float strength, float scale) {
        ElectricRenderTypes.ribbon(buffer, eye, a, b, HALO_WIDTH * scale, 0.2F, 0.4F, 1.0F, 0.1F * strength);
        ElectricRenderTypes.ribbon(buffer, eye, a, b, GLOW_WIDTH * scale, 0.4F, 0.68F, 1.0F, 0.45F * strength);
        ElectricRenderTypes.ribbon(buffer, eye, a, b, CORE_WIDTH * scale, 0.92F, 0.97F, 1.0F, strength);
    }

    private static void flare(VertexConsumer buffer, Vec3 eye, Vec3 at, float strength) {
        Vec3 look = eye.subtract(at);
        if (look.lengthSqr() < 1.0E-6D) {
            return;
        }
        look = look.normalize();
        Vec3 right = look.cross(Math.abs(look.y) < 0.95D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D))
                .normalize();
        Vec3 up = right.cross(look);
        for (Vec3 arm : new Vec3[] {right, up}) {
            ElectricRenderTypes.ribbon(buffer, eye, at.subtract(arm.scale(0.16D)), at.add(arm.scale(0.16D)), 0.035F,
                    0.85F, 0.93F, 1.0F, 0.8F * strength);
            ElectricRenderTypes.ribbon(buffer, eye, at.subtract(arm.scale(0.09D)), at.add(arm.scale(0.09D)), 0.12F,
                    0.4F, 0.65F, 1.0F, 0.35F * strength);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ElectricRenderTypes.GLOW;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double dx, double dy, double dz) {
            return new ElectricArcParticle(level, x, y, z, dx, dy, dz);
        }
    }
}
