package net.multyfora.sta.radiation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fuel.Enrichment;
import net.multyfora.sta.fuel.FuelRodBlockEntity;
import net.multyfora.sta.reactor.MeltdownTuning;
import net.multyfora.sta.reactor.corium.CoriumBlockEntity;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class RadiationSources {

    private static final Map<Item, SourceSpec> ITEMS = new ConcurrentHashMap<>();
    private static final Map<Block, SourceSpec> BLOCKS = new ConcurrentHashMap<>();
    private static final double CONTAMINATION_GAMMA = 0.002D;
    private static final double CONTAMINATION_BETA = 0.02D;
    private static final double CONTAMINATION_RANGE = 6.0D;
    private static final double FISSION_PRODUCT_RANGE = 40.0D;
    private static final double CORE_GRAY = 15.0D;
    private static final double CORE_RANGE = 48.0D;
    private static final int MAX_DEPTH = 2;
    private static final TagKey<Item> RADIOACTIVE_ITEMS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radioactive"));
    private static final TagKey<Block> RADIOACTIVE_BLOCKS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radioactive"));
    private static final SourceSpec TAGGED = SourceSpec.of(2.0E-6D, RadiationType.GAMMA, 10.0D);

    private RadiationSources() {
    }

    public static void registerItem(Item item, SourceSpec spec) {
        ITEMS.put(item, spec);
    }

    public static void registerBlock(Block block, SourceSpec spec) {
        BLOCKS.put(block, spec);
    }

    @Nullable
    public static SourceSpec item(Item item) {
        SourceSpec spec = ITEMS.get(item);
        return spec == null && item.builtInRegistryHolder().is(RADIOACTIVE_ITEMS) ? TAGGED : spec;
    }

    @Nullable
    public static SourceSpec block(Block block) {
        SourceSpec spec = BLOCKS.get(block);
        return spec == null && block.builtInRegistryHolder().is(RADIOACTIVE_BLOCKS) ? TAGGED : spec;
    }

    public static boolean isRadioactive(BlockState state) {
        return BLOCKS.containsKey(state.getBlock()) || state.is(RADIOACTIVE_BLOCKS);
    }

    public static boolean hasBlockSources() {
        return !BLOCKS.isEmpty();
    }

    public static void bootstrap() {
        ITEMS.clear();
        BLOCKS.clear();
        double years = 3.0D * 365.0D;
        SourceSpec ore = SourceSpec.of(2.0E-6D, RadiationType.GAMMA, 10.0D);
        SourceSpec deepOre = SourceSpec.of(2.5E-6D, RadiationType.GAMMA, 10.0D);
        registerItem(SplittheAtom.URANIUM_ORE_ITEM.get(), ore);
        registerItem(SplittheAtom.DEEPSLATE_URANIUM_ORE_ITEM.get(), deepOre);
        registerItem(SplittheAtom.URANIUM_BEARING_PEGMATITE_ITEM.get(), ore);
        registerItem(SplittheAtom.RAW_URANIUM_ITEM.get(), SourceSpec.of(2.0E-6D, RadiationType.GAMMA, 10.0D));
        registerItem(SplittheAtom.CRUSHED_URANIUM_ORE.get(),
                SourceSpec.of(2.0E-6D, RadiationType.GAMMA, 10.0D).dispersible(years));
        registerItem(SplittheAtom.YELLOWCAKE.get(), SourceSpec.of(1.0E-6D, RadiationType.GAMMA, 8.0D).dispersible(years));
        registerItem(SplittheAtom.URANIUM_OXIDE_POWDER.get(),
                SourceSpec.of(1.0E-6D, RadiationType.GAMMA, 8.0D).dispersible(years));
        registerItem(SplittheAtom.URANIUM_HEXAFLUORIDE.get(),
                SourceSpec.of(1.2E-6D, RadiationType.GAMMA, 8.0D).dispersible(years));
        registerItem(SplittheAtom.FUEL_PELLET.get(), SourceSpec.of(1.5E-6D, RadiationType.GAMMA, 8.0D));
        registerItem(SplittheAtom.FUEL_ROD_ITEM.get(), SourceSpec.of(2.0E-5D, RadiationType.GAMMA, 12.0D));
        registerItem(SplittheAtom.DEPLETED_URANIUM_TAMPER.get(), SourceSpec.of(3.0E-5D, RadiationType.BETA, 3.0D));
        registerItem(SplittheAtom.URANIUM_PIT.get(), SourceSpec.of(2.0E-5D, RadiationType.GAMMA, 12.0D));
        registerItem(SplittheAtom.NEUTRON_INITIATOR.get(), SourceSpec.of(2.0E-4D, RadiationType.NEUTRON, 10.0D));
        registerItem(SplittheAtom.FUSION_SECONDARY.get(), SourceSpec.of(5.0E-6D, RadiationType.BETA, 3.0D));
        registerItem(SplittheAtom.CORIUM_ITEM.get(),
                SourceSpec.of(0.05D, RadiationType.GAMMA, 24.0D).dispersible(30.0D * 365.0D));
        registerItem(SplittheAtom.NUCLEAR_WASTE.get(),
                SourceSpec.of(0.02D, RadiationType.GAMMA, 32.0D).dispersible(30.0D * 365.0D));
        registerItem(SplittheAtom.NUCLEAR_BOMB_SMALL_ITEM.get(), SourceSpec.of(5.0E-5D, RadiationType.GAMMA, 12.0D));
        registerItem(SplittheAtom.NUCLEAR_BOMB_MEDIUM_ITEM.get(), SourceSpec.of(1.0E-4D, RadiationType.GAMMA, 14.0D));
        registerItem(SplittheAtom.NUCLEAR_BOMB_LARGE_ITEM.get(), SourceSpec.of(1.5E-4D, RadiationType.GAMMA, 16.0D));

        registerBlock(SplittheAtom.URANIUM_ORE.get(), ore);
        registerBlock(SplittheAtom.DEEPSLATE_URANIUM_ORE.get(), deepOre);
        registerBlock(SplittheAtom.URANIUM_BEARING_PEGMATITE.get(), ore);
        registerBlock(SplittheAtom.FUEL_ROD.get(), SourceSpec.of(2.0E-5D, RadiationType.GAMMA, 12.0D));
        registerBlock(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), SourceSpec.of(5.0E-5D, RadiationType.GAMMA, 12.0D));
        registerBlock(SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), SourceSpec.of(1.0E-4D, RadiationType.GAMMA, 14.0D));
        registerBlock(SplittheAtom.NUCLEAR_BOMB_LARGE.get(), SourceSpec.of(1.5E-4D, RadiationType.GAMMA, 16.0D));
    }

    public static double enrichmentFactor(@Nullable Float enrichment) {
        double percent = enrichment == null ? Enrichment.NATURAL : enrichment;
        return Math.min(3.0D, 0.6D + percent / 4.0D);
    }

    public static Emission stack(ItemStack stack, long gameTime) {
        Emission emission = new Emission();
        accumulate(stack, emission, 1.0D, 0, gameTime);
        return emission;
    }

    public static void accumulate(ItemStack stack, Emission emission, double multiplier, int depth, long gameTime) {
        if (stack.isEmpty() || !RadiationConfig.itemSources()) {
            return;
        }
        double scale = RadiationConfig.itemScale() * multiplier;
        SourceSpec spec = item(stack.getItem());
        if (spec != null) {
            double factor = scale * stack.getCount();
            if (Enrichment.has(stack) || stack.is(SplittheAtom.FUEL_PELLET.get())
                    || stack.is(SplittheAtom.FUEL_ROD_ITEM.get())) {
                factor *= enrichmentFactor(Enrichment.get(stack));
            }
            emission.add(spec, factor);
        }
        Irradiation irradiation = stack.get(Irradiation.COMPONENT.get());
        if (irradiation != null) {
            emission.add(RadiationType.GAMMA, irradiation.grayPerHour(gameTime) * scale * stack.getCount(),
                    FISSION_PRODUCT_RANGE);
        }
        float contaminated = Contamination.get(stack);
        if (contaminated > 0.0F) {
            double factor = scale * stack.getCount() * contaminated;
            emission.add(RadiationType.GAMMA, CONTAMINATION_GAMMA * factor, CONTAMINATION_RANGE);
            emission.add(RadiationType.BETA, CONTAMINATION_BETA * factor, CONTAMINATION_RANGE);
        }
        int drummed = WasteDrumItem.contents(stack);
        if (drummed > 0) {
            accumulate(new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), drummed * stack.getCount()), emission,
                    multiplier * RadiationConfig.wasteDrumTransmission(), depth + 1, gameTime);
        }
        if (depth >= MAX_DEPTH) {
            return;
        }
        ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
        if (contents != null && contents != ItemContainerContents.EMPTY) {
            double pass = stack.getItem() instanceof BlockItem blockItem
                    && blockItem.getBlock() instanceof ShulkerBoxBlock ? RadiationConfig.containerTransmission() : 1.0D;
            for (ItemStack inner : contents.nonEmptyItems()) {
                accumulate(inner, emission, multiplier * pass, depth + 1, gameTime);
            }
        }
        BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) {
            for (ItemStack inner : bundle.items()) {
                accumulate(inner, emission, multiplier, depth + 1, gameTime);
            }
        }
    }

    public static void wasteDrum(WasteDrumBlockEntity drum, Emission emission, long gameTime) {
        accumulate(drum.contents(), emission, RadiationConfig.wasteDrumTransmission(), 0, gameTime);
    }

    public static void corium(CoriumBlockEntity corium, Emission emission, long gameTime) {
        double scale = RadiationConfig.blockScale();
        emission.add(RadiationType.GAMMA, corium.grayPerHour(gameTime) * scale, MeltdownTuning.CORIUM_RANGE);
        emission.add(RadiationType.NEUTRON, 0.05D * corium.grayPerHour(gameTime) * scale, CORE_RANGE);
    }

    public static void fuelRod(FuelRodBlockEntity rod, Emission emission, long gameTime) {
        SourceSpec spec = BLOCKS.get(rod.getBlockState().getBlock());
        double scale = RadiationConfig.blockScale();
        if (spec != null) {
            emission.add(spec, scale * enrichmentFactor(rod.getEnrichment()));
        }
        emission.add(RadiationType.GAMMA, rod.getIrradiation().grayPerHour(gameTime) * scale, FISSION_PRODUCT_RANGE);
        double activity = rod.activity(gameTime);
        if (activity > 0.0D) {
            emission.add(RadiationType.GAMMA, CORE_GRAY * 0.5D * activity * scale, CORE_RANGE);
            emission.add(RadiationType.NEUTRON, CORE_GRAY * 0.5D * activity * scale, CORE_RANGE);
        }
    }
}
