package net.multyfora.sta.particle;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

public record DropletParticleOptions(Vector3f wall) implements ParticleOptions {

    public static final Vector3f FREE = new Vector3f();

    public static final MapCodec<DropletParticleOptions> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    ExtraCodecs.VECTOR3F.fieldOf("wall").forGetter(DropletParticleOptions::wall)
            ).apply(instance, DropletParticleOptions::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DropletParticleOptions> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VECTOR3F, DropletParticleOptions::wall, DropletParticleOptions::new);

    public DropletParticleOptions(double nx, double ny, double nz) {
        this(new Vector3f((float) nx, (float) ny, (float) nz));
    }

    public boolean isFreeFalling() {
        return wall.x == 0.0F && wall.y == 0.0F && wall.z == 0.0F;
    }

    public Vec3 inwardNormal() {
        if (isFreeFalling()) {
            return Vec3.ZERO;
        }
        double length = Math.sqrt(wall.x * wall.x + wall.y * wall.y + wall.z * wall.z);
        if (length < 1.0E-6D) {
            return Vec3.ZERO;
        }
        return new Vec3(wall.x / length, wall.y / length, wall.z / length);
    }

    @Override
    public ParticleType<?> getType() {
        return StaParticles.CONDENSE.get();
    }
}
