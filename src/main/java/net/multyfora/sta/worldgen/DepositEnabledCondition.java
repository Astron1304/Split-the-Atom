package net.multyfora.sta.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

import net.multyfora.sta.SplittheAtom;

import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public record DepositEnabledCondition(String ore) implements ICondition {

    public static final MapCodec<DepositEnabledCondition> CODEC =
            Codec.STRING.fieldOf("ore").xmap(DepositEnabledCondition::new, DepositEnabledCondition::ore);

    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, SplittheAtom.MODID);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<DepositEnabledCondition>> DEPOSIT_ENABLED =
            CONDITIONS.register("deposit_enabled", () -> CODEC);

    @Override
    public boolean test(IContext context) {
        return WorldgenConfig.deposit(ore);
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
