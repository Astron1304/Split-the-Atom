package net.multyfora.sta.worldgen;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StaFeatures {

    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE,
            SplittheAtom.MODID);

    public static final DeferredHolder<Feature<?>, DepositFeature> DEPOSIT = FEATURES.register("deposit",
            () -> new DepositFeature(DepositConfiguration.CODEC));

    private StaFeatures() {
    }
}
