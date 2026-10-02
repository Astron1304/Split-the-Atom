package net.multyfora.sta.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record SteamJetOptions(float reach, float size, int direction) implements ParticleOptions {

    public static final MapCodec<SteamJetOptions> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.FLOAT.fieldOf("reach").forGetter(SteamJetOptions::reach),
                    Codec.FLOAT.fieldOf("size").forGetter(SteamJetOptions::size),
                    Codec.INT.fieldOf("direction").forGetter(SteamJetOptions::direction)
            ).apply(instance, SteamJetOptions::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SteamJetOptions> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, SteamJetOptions::reach,
                    ByteBufCodecs.FLOAT, SteamJetOptions::size,
                    ByteBufCodecs.VAR_INT, SteamJetOptions::direction,
                    SteamJetOptions::new);

    public Direction face() {
        return Direction.from3DDataValue(direction);
    }

    @Override
    public ParticleType<?> getType() {
        return StaParticles.STEAM_JET.get();
    }
}
