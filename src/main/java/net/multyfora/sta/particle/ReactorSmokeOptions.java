package net.multyfora.sta.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record ReactorSmokeOptions(float scale, float glow, float lift) implements ParticleOptions {

    public static final MapCodec<ReactorSmokeOptions> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.FLOAT.fieldOf("scale").forGetter(ReactorSmokeOptions::scale),
                    Codec.FLOAT.optionalFieldOf("glow", 0.0F).forGetter(ReactorSmokeOptions::glow),
                    Codec.FLOAT.optionalFieldOf("lift", 1.0F).forGetter(ReactorSmokeOptions::lift)
            ).apply(instance, ReactorSmokeOptions::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ReactorSmokeOptions> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, ReactorSmokeOptions::scale,
                    ByteBufCodecs.FLOAT, ReactorSmokeOptions::glow,
                    ByteBufCodecs.FLOAT, ReactorSmokeOptions::lift,
                    ReactorSmokeOptions::new);

    @Override
    public ParticleType<?> getType() {
        return StaParticles.REACTOR_SMOKE.get();
    }
}
