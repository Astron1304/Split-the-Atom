package net.multyfora.sta.particle;

import net.multyfora.sta.SplittheAtom;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.core.registries.Registries;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StaParticles {

    public static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, SplittheAtom.MODID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STEAM =
            PARTICLES.register("steam", () -> new SimpleParticleType(true));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AIR_OUT =
            PARTICLES.register("air_out", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AIR_IN =
            PARTICLES.register("air_in", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, ParticleType<DropletParticleOptions>> CONDENSE =
            PARTICLES.register("condense", () -> new ParticleType<DropletParticleOptions>(true) {
                @Override
                public MapCodec<DropletParticleOptions> codec() {
                    return DropletParticleOptions.CODEC;
                }

                @Override
                public StreamCodec<? super RegistryFriendlyByteBuf, DropletParticleOptions> streamCodec() {
                    return DropletParticleOptions.STREAM_CODEC;
                }
            });

    public static final DeferredHolder<ParticleType<?>, ParticleType<BurstParticleOptions>> BURST =
            PARTICLES.register("burst", () -> new ParticleType<BurstParticleOptions>(true) {
                @Override
                public MapCodec<BurstParticleOptions> codec() {
                    return BurstParticleOptions.CODEC;
                }

                @Override
                public StreamCodec<? super RegistryFriendlyByteBuf, BurstParticleOptions> streamCodec() {
                    return BurstParticleOptions.STREAM_CODEC;
                }
            });

    public static final DeferredHolder<ParticleType<?>, ParticleType<BurstGlowOptions>> BURST_GLOW =
            PARTICLES.register("burst_glow", () -> new ParticleType<BurstGlowOptions>(true) {
                @Override
                public MapCodec<BurstGlowOptions> codec() {
                    return BurstGlowOptions.CODEC;
                }

                @Override
                public StreamCodec<? super RegistryFriendlyByteBuf, BurstGlowOptions> streamCodec() {
                    return BurstGlowOptions.STREAM_CODEC;
                }
            });

    public static final DeferredHolder<ParticleType<?>, ParticleType<SteamJetOptions>> STEAM_JET =
            PARTICLES.register("steam_jet", () -> new ParticleType<SteamJetOptions>(true) {
                @Override
                public MapCodec<SteamJetOptions> codec() {
                    return SteamJetOptions.CODEC;
                }

                @Override
                public StreamCodec<? super RegistryFriendlyByteBuf, SteamJetOptions> streamCodec() {
                    return SteamJetOptions.STREAM_CODEC;
                }
            });

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FALLOUT_DUST =
            PARTICLES.register("fallout_dust", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FALLOUT_ASH =
            PARTICLES.register("fallout_ash", () -> new SimpleParticleType(false));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ELECTRIC_ARC =
            PARTICLES.register("electric_arc", () -> new SimpleParticleType(true));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ELECTRIC_SPARK =
            PARTICLES.register("electric_spark", () -> new SimpleParticleType(true));

    public static final DeferredHolder<ParticleType<?>, ParticleType<ReactorSmokeOptions>> REACTOR_SMOKE =
            PARTICLES.register("reactor_smoke", () -> new ParticleType<ReactorSmokeOptions>(true) {
                @Override
                public MapCodec<ReactorSmokeOptions> codec() {
                    return ReactorSmokeOptions.CODEC;
                }

                @Override
                public StreamCodec<? super RegistryFriendlyByteBuf, ReactorSmokeOptions> streamCodec() {
                    return ReactorSmokeOptions.STREAM_CODEC;
                }
            });

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EMBER =
            PARTICLES.register("ember", () -> new SimpleParticleType(true));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> IONIZED_AIR =
            PARTICLES.register("ionized_air", () -> new SimpleParticleType(true));

    private StaParticles() {
    }
}
