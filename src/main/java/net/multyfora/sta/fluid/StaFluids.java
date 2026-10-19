package net.multyfora.sta.fluid;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;

import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class StaFluids {

    public static final int STEAM_TINT = 0xD8EDF2F5;
    public static final int STEAM_VISCOSITY = 200;

    public static final ResourceLocation STEAM_TEXTURE =
            ResourceLocation.withDefaultNamespace("block/white_concrete");

    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, SplittheAtom.MODID);
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, SplittheAtom.MODID);

    public static final DeferredHolder<FluidType, FluidType> STEAM_TYPE = FLUID_TYPES.register("steam",
            () -> new FluidType(FluidType.Properties.create()
                    .density(0)
                    .viscosity(STEAM_VISCOSITY)
                    .temperature((int) Math.round(HeatTuning.AMBIENT_TEMPERATURE))
                    .canPushEntity(false)
                    .canSwim(false)
                    .canDrown(false)
                    .canExtinguish(true)
                    .canConvertToSource(false)
                    .supportsBoating(false)));

    public static final DeferredHolder<Fluid, Fluid> STEAM =
            FLUIDS.register("steam", () -> new SteamFluid(STEAM_TYPE::get));

    public static final ResourceLocation URANIUM_SOLUTION_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/uranium_solution");

    public static final DeferredHolder<FluidType, FluidType> URANIUM_SOLUTION_TYPE = FLUID_TYPES.register(
            "uranium_solution", () -> new FluidType(FluidType.Properties.create()
                    .canConvertToSource(false)
                    .supportsBoating(false)));

    public static final DeferredHolder<Fluid, Fluid> URANIUM_SOLUTION =
            FLUIDS.register("uranium_solution", () -> new SteamFluid(URANIUM_SOLUTION_TYPE::get));

    private StaFluids() {
    }
}
