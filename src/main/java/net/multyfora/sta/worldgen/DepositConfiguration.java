package net.multyfora.sta.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;

public record DepositConfiguration(List<OreConfiguration.TargetBlockState> targets, IntProvider size)
        implements FeatureConfiguration {

    public static final Codec<DepositConfiguration> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.list(OreConfiguration.TargetBlockState.CODEC).fieldOf("targets")
                    .forGetter(DepositConfiguration::targets),
            IntProvider.codec(1, 64).fieldOf("size").forGetter(DepositConfiguration::size))
            .apply(instance, DepositConfiguration::new));
}
