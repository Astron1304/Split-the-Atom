package net.multyfora.sta;


import com.simibubi.create.content.decoration.encasing.CasingBlock;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.multyfora.sta.casing.SteelCasingClient;
import net.multyfora.sta.turbine.TurbineCasing;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import java.util.Map;

import net.multyfora.sta.centrifuge.BasicCentrifugeBlock;
import net.multyfora.sta.cherenkov.CherenkovClient;
import net.multyfora.sta.nuke.NukeClient;
import net.multyfora.sta.centrifuge.BasicCentrifugeBlockEntity;
import net.multyfora.sta.fuel.Enrichment;
import net.multyfora.sta.fuel.EnrichmentShapedRecipe;
import net.multyfora.sta.fuel.FuelRodBlock;
import net.multyfora.sta.fuel.FuelRodBlockEntity;
import net.multyfora.sta.fuel.FuelRodRenderer;
import net.multyfora.sta.centrifuge.BasicCentrifugeRenderer;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.WaterHeat;
import net.multyfora.sta.particle.StaParticleRegistration;
import net.multyfora.sta.particle.StaParticles;
import net.multyfora.sta.pressuriser.PressuriserBlock;
import net.multyfora.sta.pressuriser.PressuriserBlockEntity;
import net.multyfora.sta.pipe.ReinforcedFluidPipeBlock;
import net.multyfora.sta.pipe.ReinforcedFluidPipeBlockEntity;
import net.multyfora.sta.pipe.ReinforcedPipeModel;
import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.pump.IndustrialPumpBlockEntity;
import net.multyfora.sta.pump.IndustrialPumpRenderer;
import net.multyfora.sta.reactor.ControlRodBlock;
import net.multyfora.sta.reactor.ReactorHeatPipeBlock;
import net.multyfora.sta.tank.ReinforcedTankBlock;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.tank.ReinforcedTankItem;
import net.multyfora.sta.tank.ReinforcedTankModel;
import net.multyfora.sta.tank.ReinforcedTankRenderer;
import net.multyfora.sta.turbine.BigTurbineBlock;
import net.multyfora.sta.turbine.BigTurbineVisual;
import net.multyfora.sta.turbine.SmallTurbineBlock;
import net.multyfora.sta.turbine.SmallTurbineBlockEntity;
import net.multyfora.sta.turbine.SmallTurbineModel;
import net.multyfora.sta.turbine.SmallTurbineVisual;
import net.multyfora.sta.turbine.TurbineCapItem;
import net.multyfora.sta.turbine.TurbineCapVisual;
import net.multyfora.sta.turbine.TurbineCasingCapBlock;
import net.multyfora.sta.turbine.TurbineCasingCapBlockEntity;
import net.multyfora.sta.turbine.TurbineCasingStructuralBlock;
import net.multyfora.sta.turbine.TurbineCasingStructuralBlockEntity;
import net.multyfora.sta.vat.ReactorGlassCasingBlock;
import net.multyfora.sta.vat.SteelVatBlock;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatItem;
import net.multyfora.sta.vat.SteelVatRenderer;
import net.multyfora.sta.worldgen.StaFeatures;

import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(SplittheAtom.MODID)
public class SplittheAtom {
    public static final String MODID = "sta";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);


    public static final DeferredBlock<Block> DEEPSLATE_URANIUM_ORE = BLOCKS.register("deepslate_uranium_ore",
            ()-> new DropExperienceBlock(UniformInt.of(2, 4),
                    BlockBehaviour.Properties.of().strength(3f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE)));

    public static final DeferredItem<BlockItem> DEEPSLATE_URANIUM_ORE_ITEM = ITEMS.registerItem(
            "deepslate_uranium_ore", properties -> new BlockItem(DEEPSLATE_URANIUM_ORE.get(), properties));

    public static final DeferredItem<Item> RAW_URANIUM_ITEM = ITEMS.registerItem(
            "raw_uranium", Item::new);

    public static final DeferredBlock<CasingBlock> STEEL_CASING = BLOCKS.register("steel_casing",
            ()-> new CasingBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ANDESITE).mapColor(MapColor.COLOR_BLACK).sound(SoundType.COPPER)));

    public static  final DeferredItem<BlockItem> STEEL_CASING_ITEM = ITEMS.registerItem(
            "steel_casing", properties -> new BlockItem(STEEL_CASING.get(), properties));

    public static final DeferredBlock<SteelVatBlock> STEEL_VAT = BLOCKS.register("steel_vat",
            () -> new SteelVatBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ANDESITE).mapColor(MapColor.COLOR_BLACK).sound(SoundType.COPPER)));

    public static final DeferredItem<SteelVatItem> STEEL_VAT_ITEM = ITEMS.registerItem(
            "steel_vat", properties -> new SteelVatItem(STEEL_VAT.get(), properties));

    public static final DeferredBlock<ReactorGlassCasingBlock> REACTOR_GLASS_CASING = BLOCKS.register("reactor_glass_casing",
            () -> new ReactorGlassCasingBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ANDESITE).mapColor(MapColor.NONE)
                    .sound(SoundType.GLASS).noOcclusion().isValidSpawn(Blocks::never).isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)));

    public static final DeferredItem<SteelVatItem> REACTOR_GLASS_CASING_ITEM = ITEMS.registerItem(
            "reactor_glass_casing", properties -> new SteelVatItem(REACTOR_GLASS_CASING.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteelVatBlockEntity>> STEEL_VAT_ENTITY =
            BLOCK_ENTITIES.register("steel_vat", () -> BlockEntityType.Builder
                    .of(SteelVatBlockEntity::new, STEEL_VAT.get(), REACTOR_GLASS_CASING.get())
                    .build(null));

    public static final DeferredBlock<FuelRodBlock> FUEL_ROD = BLOCKS.register("fuel_rod",
            () -> new FuelRodBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));

    public static final DeferredItem<BlockItem> FUEL_ROD_ITEM = ITEMS.registerItem(
            "fuel_rod", properties -> new BlockItem(FUEL_ROD.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FuelRodBlockEntity>> FUEL_ROD_ENTITY =
            BLOCK_ENTITIES.register("fuel_rod", () -> BlockEntityType.Builder
                    .of(FuelRodBlockEntity::new, FUEL_ROD.get())
                    .build(null));

    public static final DeferredBlock<ControlRodBlock> CONTROL_ROD = BLOCKS.register("control_rod",
            () -> new ControlRodBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));

    public static final DeferredItem<BlockItem> CONTROL_ROD_ITEM = ITEMS.registerItem(
            "control_rod", properties -> new BlockItem(CONTROL_ROD.get(), properties));

    public static final DeferredBlock<ReactorHeatPipeBlock> REACTOR_HEAT_PIPE = BLOCKS.register("reactor_heat_pipe",
            () -> new ReactorHeatPipeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK)));

    public static final DeferredItem<BlockItem> REACTOR_HEAT_PIPE_ITEM = ITEMS.registerItem(
            "reactor_heat_pipe", properties -> new BlockItem(REACTOR_HEAT_PIPE.get(), properties));

    public static final DeferredItem<Item> FUEL_PELLET = ITEMS.registerSimpleItem("fuel_pellet");

    public static final DeferredItem<Item> ZIRCONIUM_INGOT = ITEMS.registerSimpleItem("zirconium_ingot");

    public static final DeferredBlock<Block> URANIUM_ORE = BLOCKS.register("uranium_ore",
            () -> new DropExperienceBlock(UniformInt.of(2, 4), BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));

    public static final DeferredItem<BlockItem> URANIUM_ORE_ITEM = ITEMS.registerSimpleBlockItem(URANIUM_ORE);

    public static final DeferredBlock<Block> FLUORITE_ORE = BLOCKS.register("fluorite_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));

    public static final DeferredItem<BlockItem> FLUORITE_ORE_ITEM = ITEMS.registerSimpleBlockItem(FLUORITE_ORE);

    public static final DeferredBlock<Block> ZIRCONIUM_ORE = BLOCKS.register("zirconium_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));

    public static final DeferredItem<BlockItem> ZIRCONIUM_ORE_ITEM = ITEMS.registerSimpleBlockItem(ZIRCONIUM_ORE);

    public static final DeferredItem<Item> CRUSHED_URANIUM_ORE = ITEMS.registerSimpleItem("crushed_uranium_ore");

    public static final DeferredItem<Item> YELLOWCAKE = ITEMS.registerSimpleItem("yellowcake");

    public static final DeferredItem<Item> CRUSHED_FLUORITE = ITEMS.registerSimpleItem("crushed_fluorite");

    public static final DeferredItem<Item> FLUORIDE = ITEMS.registerSimpleItem("fluoride");

    public static final DeferredItem<Item> URANIUM_HEXAFLUORIDE = ITEMS.registerSimpleItem("uranium_hexafluoride");

    public static final DeferredItem<Item> URANIUM_OXIDE_POWDER = ITEMS.registerSimpleItem("uranium_oxide_powder");

    public static final DeferredItem<Item> NUCLEAR_WASTE = ITEMS.registerSimpleItem("nuclear_waste");


    public static final DeferredBlock<ReinforcedTankBlock> REINFORCED_TANK = BLOCKS.register(
            "reinforced_tank", () -> new ReinforcedTankBlock());

    public static final DeferredItem<ReinforcedTankItem> REINFORCED_TANK_ITEM = ITEMS.registerItem(
            "reinforced_tank", ReinforcedTankItem::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReinforcedTankBlockEntity>> REINFORCED_TANK_ENTITY =
            BLOCK_ENTITIES.register("reinforced_tank", () -> BlockEntityType.Builder
                    .of(ReinforcedTankBlockEntity::new, REINFORCED_TANK.get())
                    .build(null));

    public static final DeferredBlock<ReinforcedFluidPipeBlock> REINFORCED_FLUID_PIPE = BLOCKS.register(
            "reinforced_fluid_pipe", () -> new ReinforcedFluidPipeBlock());

    public static final DeferredItem<BlockItem> REINFORCED_FLUID_PIPE_ITEM = ITEMS.registerItem(
            "reinforced_fluid_pipe",
            properties -> new BlockItem(REINFORCED_FLUID_PIPE.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReinforcedFluidPipeBlockEntity>> REINFORCED_FLUID_PIPE_ENTITY =
            BLOCK_ENTITIES.register("reinforced_fluid_pipe", () -> BlockEntityType.Builder
                    .of(ReinforcedFluidPipeBlockEntity::new, REINFORCED_FLUID_PIPE.get())
                    .build(null));

    public static final DeferredBlock<PressuriserBlock> PRESSURISER = BLOCKS.register(
            "pressuriser", () -> new PressuriserBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK).noOcclusion()));

    public static final DeferredItem<BlockItem> PRESSURISER_ITEM = ITEMS.registerItem(
            "pressuriser", properties -> new BlockItem(PRESSURISER.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressuriserBlockEntity>> PRESSURISER_ENTITY =
            BLOCK_ENTITIES.register("pressuriser", () -> BlockEntityType.Builder
                    .of(PressuriserBlockEntity::new, PRESSURISER.get())
                    .build(null));

    public static final DeferredBlock<BasicCentrifugeBlock> BASIC_CENTRIFUGE = BLOCKS.register(
            "basic_centrifuge", () -> new BasicCentrifugeBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));

    public static final DeferredItem<BlockItem> BASIC_CENTRIFUGE_ITEM = ITEMS.registerItem(
            "basic_centrifuge", properties -> new BlockItem(BASIC_CENTRIFUGE.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BasicCentrifugeBlockEntity>> BASIC_CENTRIFUGE_ENTITY =
            BLOCK_ENTITIES.register("basic_centrifuge", () -> BlockEntityType.Builder
                    .of(BasicCentrifugeBlockEntity::new, BASIC_CENTRIFUGE.get())
                    .build(null));

    public static final DeferredBlock<IndustrialPumpBlock> INDUSTRIAL_PUMP = BLOCKS.register(
            "industrial_pump", () -> new IndustrialPumpBlock());

    public static final DeferredItem<BlockItem> INDUSTRIAL_PUMP_ITEM = ITEMS.registerItem(
            "industrial_pump", properties -> new BlockItem(INDUSTRIAL_PUMP.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IndustrialPumpBlockEntity>> INDUSTRIAL_PUMP_ENTITY =
            BLOCK_ENTITIES.register("industrial_pump", () -> BlockEntityType.Builder
                    .of(IndustrialPumpBlockEntity::new, INDUSTRIAL_PUMP.get())
                    .build(null));

    public static final DeferredBlock<SmallTurbineBlock> SMALL_TURBINE = BLOCKS.register(
            "small_turbine", () -> new SmallTurbineBlock());

    public static final DeferredItem<BlockItem> SMALL_TURBINE_ITEM = ITEMS.registerItem(
            "small_turbine", properties -> new BlockItem(SMALL_TURBINE.get(), properties));

    public static final DeferredBlock<BigTurbineBlock> BIG_TURBINE = BLOCKS.register(
            "big_turbine", () -> new BigTurbineBlock());

    public static final DeferredItem<BlockItem> BIG_TURBINE_ITEM = ITEMS.registerItem(
            "big_turbine", properties -> new BlockItem(BIG_TURBINE.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmallTurbineBlockEntity>> SMALL_TURBINE_ENTITY =
            BLOCK_ENTITIES.register("small_turbine", () -> BlockEntityType.Builder
                    .of(SmallTurbineBlockEntity::new, SMALL_TURBINE.get(), BIG_TURBINE.get())
                    .build(null));

    public static final DeferredBlock<TurbineCasingStructuralBlock> TURBINE_CASING_STRUCTURE = BLOCKS.register(
            "turbine_casing_structure", () -> new TurbineCasingStructuralBlock());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TurbineCasingStructuralBlockEntity>> TURBINE_CASING_STRUCTURE_ENTITY =
            BLOCK_ENTITIES.register("turbine_casing_structure", () -> BlockEntityType.Builder
                    .of(TurbineCasingStructuralBlockEntity::new, TURBINE_CASING_STRUCTURE.get())
                    .build(null));

    public static final DeferredBlock<TurbineCasingCapBlock> TURBINE_CASING_CAP = BLOCKS.register(
            "turbine_casing_cap", () -> new TurbineCasingCapBlock());

    public static final DeferredItem<TurbineCapItem> TURBINE_CASING_CAP_ITEM = ITEMS.registerItem(
            "turbine_casing_cap", properties -> new TurbineCapItem(TURBINE_CASING_CAP.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TurbineCasingCapBlockEntity>> TURBINE_CASING_CAP_ENTITY =
            BLOCK_ENTITIES.register("turbine_casing_cap", () -> BlockEntityType.Builder
                    .of(TurbineCasingCapBlockEntity::new, TURBINE_CASING_CAP.get())
                    .build(null));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB =
            CREATIVE_MODE_TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.sta.main"))
                    .icon(() -> REINFORCED_TANK_ITEM.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(REINFORCED_TANK_ITEM.get());
                        output.accept(REINFORCED_FLUID_PIPE_ITEM.get());
                        output.accept(PRESSURISER_ITEM.get());
                        output.accept(BASIC_CENTRIFUGE_ITEM.get());
                        output.accept(INDUSTRIAL_PUMP_ITEM.get());
                        output.accept(SMALL_TURBINE_ITEM.get());
                        output.accept(BIG_TURBINE_ITEM.get());
                        output.accept(STEEL_CASING_ITEM.get());
                        output.accept(TURBINE_CASING_CAP_ITEM.get());
                        output.accept(DEEPSLATE_URANIUM_ORE_ITEM.get());
                        output.accept(RAW_URANIUM_ITEM.get());
                        output.accept(STEEL_VAT_ITEM.get());
                        output.accept(REACTOR_GLASS_CASING_ITEM.get());
                        output.accept(URANIUM_ORE_ITEM.get());
                        output.accept(FLUORITE_ORE_ITEM.get());
                        output.accept(ZIRCONIUM_ORE_ITEM.get());
                        output.accept(CRUSHED_URANIUM_ORE.get());
                        output.accept(YELLOWCAKE.get());
                        output.accept(CRUSHED_FLUORITE.get());
                        output.accept(FLUORIDE.get());
                        output.accept(URANIUM_HEXAFLUORIDE.get());
                        output.accept(URANIUM_OXIDE_POWDER.get());
                        output.accept(FUEL_PELLET.get());
                        output.accept(ZIRCONIUM_INGOT.get());
                        output.accept(FUEL_ROD_ITEM.get());
                        output.accept(CONTROL_ROD_ITEM.get());
                        output.accept(REACTOR_HEAT_PIPE_ITEM.get());
                        output.accept(NUCLEAR_WASTE.get());
                    })
                    .build());

    public SplittheAtom(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(SplittheAtom::onRegisterRenderers);
        modEventBus.addListener(SplittheAtom::onModelBake);
        modEventBus.addListener(SplittheAtom::onRegisterAdditionalModels);
        modEventBus.addListener(SplittheAtom::onRegisterClientExtensions);
        modContainer.registerConfig(ModConfig.Type.CLIENT, StaClientConfig.SPEC);
        if (FMLEnvironment.dist.isClient()) {
            StaParticleRegistration.registerClientHooks(modEventBus);
            CherenkovClient.registerClientHooks(modEventBus);
            NukeClient.registerClientHooks(modEventBus);
            modEventBus.addListener(SmallTurbineVisual::onClientSetup);
            modEventBus.addListener(TurbineCapVisual::onClientSetup);
            modEventBus.addListener(SteelCasingClient::onClientSetup);
        }

        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        StaFeatures.FEATURES.register(modEventBus);
        StaFluids.FLUIDS.register(modEventBus);
        StaFluids.FLUID_TYPES.register(modEventBus);
        StaParticles.PARTICLES.register(modEventBus);
        StaSounds.SOUNDS.register(modEventBus);
        Enrichment.DATA_COMPONENTS.register(modEventBus);
        EnrichmentShapedRecipe.RECIPE_SERIALIZERS.register(modEventBus);

        modEventBus.addListener(ReinforcedTankBlockEntity::registerCapabilities);
        modEventBus.addListener(SmallTurbineBlockEntity::registerCapabilities);
        modEventBus.addListener(TurbineCasingCapBlockEntity::registerCapabilities);
        modEventBus.addListener(TurbineCasingStructuralBlockEntity::registerCapabilities);
        modEventBus.addListener(BasicCentrifugeBlockEntity::registerCapabilities);
        modEventBus.addListener(SteelVatBlockEntity::registerCapabilities);

        NeoForge.EVENT_BUS.addListener(StaCommands::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(Enrichment::onTooltip);
        NeoForge.EVENT_BUS.addListener(SplittheAtom::onLevelTick);
        NeoForge.EVENT_BUS.addListener(SplittheAtom::onLevelUnload);
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(REINFORCED_TANK_ENTITY.get(), ReinforcedTankRenderer::new);
        event.registerBlockEntityRenderer(BASIC_CENTRIFUGE_ENTITY.get(), BasicCentrifugeRenderer::new);
        event.registerBlockEntityRenderer(INDUSTRIAL_PUMP_ENTITY.get(), IndustrialPumpRenderer::new);
        event.registerBlockEntityRenderer(STEEL_VAT_ENTITY.get(), SteelVatRenderer::new);
        event.registerBlockEntityRenderer(FUEL_ROD_ENTITY.get(), FuelRodRenderer::new);
        event.registerBlockEntityRenderer(TURBINE_CASING_CAP_ENTITY.get(), TurbineCapVisual.Renderer::new);
    }

    private static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(BasicCentrifugeRenderer.BASIN_MODEL);
        event.register(BasicCentrifugeRenderer.COG_MODEL);
        event.register(BasicCentrifugeRenderer.LID_MODEL);
        IndustrialPumpRenderer.registerAdditionalModels(event);
        FuelRodRenderer.registerAdditionalModels(event);
        ReinforcedPipeModel.registerAdditionalModels(event);
        SmallTurbineVisual.registerAdditionalModels(event);
        BigTurbineVisual.registerAdditionalModels(event);
    }

    private static void onModelBake(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        int wrapped = 0;
        for (var state : REINFORCED_TANK.get().getStateDefinition().getPossibleStates()) {
            ModelResourceLocation location = BlockModelShaper.stateToModelLocation(state);
            BakedModel model = models.get(location);
            if (model != null) {
                models.put(location, new ReinforcedTankModel(model));
                wrapped++;
            }
        }
        for (var state : REINFORCED_FLUID_PIPE.get().getStateDefinition().getPossibleStates()) {
            ModelResourceLocation location = BlockModelShaper.stateToModelLocation(state);
            BakedModel model = models.get(location);
            if (model != null && !(model instanceof ReinforcedPipeModel)) {
                models.put(location, ReinforcedPipeModel.withAO(model));
                wrapped++;
            }
        }
        for (var state : SMALL_TURBINE.get().getStateDefinition().getPossibleStates()) {
            if (state.getValue(SmallTurbineBlock.CASING) != TurbineCasing.NONE) {
                continue;
            }
            ModelResourceLocation location = BlockModelShaper.stateToModelLocation(state);
            BakedModel model = models.get(location);
            if (model != null && !(model instanceof SmallTurbineModel)) {
                models.put(location, new SmallTurbineModel(model));
                wrapped++;
            }
        }
        for (var state : BIG_TURBINE.get().getStateDefinition().getPossibleStates()) {
            if (state.getValue(SmallTurbineBlock.CASING) != TurbineCasing.NONE) {
                continue;
            }
            ModelResourceLocation location = BlockModelShaper.stateToModelLocation(state);
            BakedModel model = models.get(location);
            if (model != null && !(model instanceof SmallTurbineModel)) {
                models.put(location, new SmallTurbineModel(model));
                wrapped++;
            }
        }
        LOGGER.debug("Wrapped {} sta block models", wrapped);
    }

    private static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {

            @Override
            public int getTintColor() {
                return StaFluids.STEAM_TINT;
            }

            @Override
            public ResourceLocation getStillTexture() {
                return StaFluids.STEAM_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return StaFluids.STEAM_TEXTURE;
            }
        }, StaFluids.STEAM_TYPE.get());
        event.registerFluidType(new IClientFluidTypeExtensions() {

            @Override
            public ResourceLocation getStillTexture() {
                return StaFluids.URANIUM_SOLUTION_TEXTURE;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return StaFluids.URANIUM_SOLUTION_TEXTURE;
            }
        }, StaFluids.URANIUM_SOLUTION_TYPE.get());
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            WaterHeat.tick(level);
            TurbinePlantDemo.tick(level);
            ReactorPlantDemo.tick(level);
            if (level.dimension() == Level.OVERWORLD) {
                BurstDemo.tick(level);
                SteamDemo.tick(level);
            }
        }
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            WaterHeat.clearPending(level);
            TurbinePlantDemo.clear(level);
            ReactorPlantDemo.clear(level);
        }
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            SteelVatBlock.registerMovementChecks();
            ControlRodBlock.registerMovementChecks();
        });
    }
}
