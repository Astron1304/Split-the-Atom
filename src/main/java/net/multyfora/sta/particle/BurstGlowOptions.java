package net.multyfora.sta.particle;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record BurstGlowOptions(float radius, float height) implements ParticleOptions {

    public static final MapCodec<BurstGlowOptions> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.FLOAT.fieldOf("radius").forGetter(BurstGlowOptions::radius),
                    Codec.FLOAT.fieldOf("height").forGetter(BurstGlowOptions::height)
            ).apply(instance, BurstGlowOptions::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BurstGlowOptions> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, BurstGlowOptions::radius,
                    ByteBufCodecs.FLOAT, BurstGlowOptions::height,
                    BurstGlowOptions::new);

    @Override
    public ParticleType<?> getType() {
        return StaParticles.BURST_GLOW.get();
    }
}
