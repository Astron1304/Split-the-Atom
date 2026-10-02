package net.multyfora.sta.particle;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record BurstParticleOptions(float radius, float width, float height) implements ParticleOptions {

    public static final MapCodec<BurstParticleOptions> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.FLOAT.fieldOf("radius").forGetter(BurstParticleOptions::radius),
                    Codec.FLOAT.fieldOf("width").forGetter(BurstParticleOptions::width),
                    Codec.FLOAT.fieldOf("height").forGetter(BurstParticleOptions::height)
            ).apply(instance, BurstParticleOptions::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BurstParticleOptions> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, BurstParticleOptions::radius,
                    ByteBufCodecs.FLOAT, BurstParticleOptions::width,
                    ByteBufCodecs.FLOAT, BurstParticleOptions::height,
                    BurstParticleOptions::new);

    @Override
    public ParticleType<?> getType() {
        return StaParticles.BURST.get();
    }
}
