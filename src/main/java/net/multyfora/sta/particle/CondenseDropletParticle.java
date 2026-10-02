package net.multyfora.sta.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.world.phys.Vec3;


import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class CondenseDropletParticle extends TextureSheetParticle {

    private static final float GRAVITY = 0.035F;
    private static final double WALL_STANDOFF = 0.16D;
    private static final double SLIDE_SPEED = 0.035D;

    private final SpriteSet sprites;
    private final Vec3 wall;
    private final double slideSpeed;
    private final double anchorX;
    private final double anchorZ;
    private final int frame;

    CondenseDropletParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
            SpriteSet sprites, Vec3 wall) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D);
        this.sprites = sprites;
        this.wall = wall;
        this.anchorX = x;
        this.anchorZ = z;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.quadSize = 0.1F + level.random.nextFloat() * 0.09F;
        this.gravity = GRAVITY;
        this.friction = 0.9F;
        this.lifetime = 26 + level.random.nextInt(18);
        this.rCol = 0.45F;
        this.gCol = 0.7F;
        this.bCol = 1.0F;
        this.slideSpeed = SLIDE_SPEED * (0.7D + level.random.nextDouble() * 0.6D);
        this.frame = wall == Vec3.ZERO ? 0 : 1;
        this.setSprite(sprites.get(this.frame, 2));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void tick() {
        super.tick();
        this.setSprite(sprites.get(frame, 2));

        if (wall == Vec3.ZERO) {
            return;
        }

        this.yd = -this.slideSpeed;
        this.xd *= 0.7F;
        this.zd *= 0.7F;

        if (Math.abs(wall.x) > 0.5D) {
            this.x = anchorX + wall.x * WALL_STANDOFF;
            this.xd = 0.0D;
        }
        if (Math.abs(wall.z) > 0.5D) {
            this.z = anchorZ + wall.z * WALL_STANDOFF;
            this.zd = 0.0D;
        }
    }

    @Override
    public float getQuadSize(float scaleFactor) {
        float age = (float) this.age / (float) this.lifetime;
        float fade = Math.min(1.0F, age * 6.0F) * (1.0F - age);
        return this.quadSize * fade;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<DropletParticleOptions> {

        @Override
        public Particle createParticle(DropletParticleOptions options, ClientLevel level, double x, double y,
                double z, double xd, double yd, double zd) {
            return new CondenseDropletParticle(level, x, y, z, xd, yd, zd, sprites, options.inwardNormal());
        }
    }
}
