package net.multyfora.sta.fluid;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;

import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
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

    public static final ResourceLocation URANIUM_SOLUTION_STILL =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/uranium_solution_still");
    public static final ResourceLocation URANIUM_SOLUTION_FLOW =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/uranium_solution_flow");
    public static final int URANIUM_SOLUTION_FOG = 0x8FB02A;

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SplittheAtom.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SplittheAtom.MODID);

    public static final DeferredHolder<FluidType, FluidType> URANIUM_SOLUTION_TYPE = FLUID_TYPES.register(
            "uranium_solution", () -> new FluidType(FluidType.Properties.create()
                    .density(1150)
                    .viscosity(1300)
                    .temperature((int) Math.round(HeatTuning.AMBIENT_TEMPERATURE))
                    .canConvertToSource(false)
                    .canDrown(true)
                    .canSwim(true)
                    .canExtinguish(true)
                    .canHydrate(false)
                    .supportsBoating(true)
                    .fallDistanceModifier(0.0F)
                    .motionScale(0.012)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                    .sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH)));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> URANIUM_SOLUTION =
            FLUIDS.register("uranium_solution", () -> new BaseFlowingFluid.Source(uraniumSolutionProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_URANIUM_SOLUTION =
            FLUIDS.register("flowing_uranium_solution", () -> new BaseFlowingFluid.Flowing(uraniumSolutionProperties()));

    public static final DeferredBlock<LiquidBlock> URANIUM_SOLUTION_BLOCK = BLOCKS.register("uranium_solution",
            () -> new LiquidBlock(URANIUM_SOLUTION.get(), BlockBehaviour.Properties.ofFullCopy(Blocks.WATER)
                    .mapColor(MapColor.COLOR_LIGHT_GREEN)));

    public static final DeferredItem<BucketItem> URANIUM_SOLUTION_BUCKET = ITEMS.registerItem("uranium_solution_bucket",
            properties -> new BucketItem(URANIUM_SOLUTION.get(), properties.craftRemainder(Items.BUCKET).stacksTo(1)));

    public static final ResourceLocation MINERAL_BRINE_STILL =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/mineral_brine_still");
    public static final ResourceLocation MINERAL_BRINE_FLOW =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/mineral_brine_flow");
    public static final int MINERAL_BRINE_TINT = 0xFFFFFFFF;

    public static final DeferredHolder<FluidType, FluidType> MINERAL_BRINE_TYPE = FLUID_TYPES.register(
            "mineral_brine", () -> new FluidType(FluidType.Properties.create()
                    .temperature((int) Math.round(HeatTuning.AMBIENT_TEMPERATURE))
                    .canConvertToSource(true)
                    .canDrown(true)
                    .canSwim(true)
                    .canExtinguish(true)
                    .canHydrate(true)
                    .supportsBoating(true)
                    .fallDistanceModifier(0.0F)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
                    .sound(SoundActions.FLUID_VAPORIZE, SoundEvents.FIRE_EXTINGUISH)));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> MINERAL_BRINE =
            FLUIDS.register("mineral_brine", () -> new BaseFlowingFluid.Source(mineralBrineProperties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_MINERAL_BRINE =
            FLUIDS.register("flowing_mineral_brine", () -> new BaseFlowingFluid.Flowing(mineralBrineProperties()));

    public static final DeferredBlock<LiquidBlock> MINERAL_BRINE_BLOCK = BLOCKS.register("mineral_brine",
            () -> new LiquidBlock(MINERAL_BRINE.get(), BlockBehaviour.Properties.ofFullCopy(Blocks.WATER)
                    .mapColor(MapColor.TERRACOTTA_LIGHT_GRAY)));

    public static final DeferredItem<BucketItem> MINERAL_BRINE_BUCKET = ITEMS.registerItem("mineral_brine_bucket",
            properties -> new BucketItem(MINERAL_BRINE.get(), properties.craftRemainder(Items.BUCKET).stacksTo(1)));

    private static BaseFlowingFluid.Properties mineralBrineProperties() {
        return new BaseFlowingFluid.Properties(MINERAL_BRINE_TYPE, MINERAL_BRINE, FLOWING_MINERAL_BRINE)
                .block(MINERAL_BRINE_BLOCK)
                .bucket(MINERAL_BRINE_BUCKET);
    }

    private static BaseFlowingFluid.Properties uraniumSolutionProperties() {
        return new BaseFlowingFluid.Properties(URANIUM_SOLUTION_TYPE, URANIUM_SOLUTION, FLOWING_URANIUM_SOLUTION)
                .block(URANIUM_SOLUTION_BLOCK)
                .bucket(URANIUM_SOLUTION_BUCKET)
                .slopeFindDistance(3)
                .levelDecreasePerBlock(2)
                .tickRate(15)
                .explosionResistance(100.0F);
    }

    private StaFluids() {
    }
}
