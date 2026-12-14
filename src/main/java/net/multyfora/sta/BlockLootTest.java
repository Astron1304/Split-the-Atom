package net.multyfora.sta;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;


import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.multyfora.sta.cable.EncasedCableBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class BlockLootTest {

    @GameTest(template = "empty3x3x4")
    public static void everyBlockDropsItselfToAPickaxe(GameTestHelper helper) {
        for (Block block : modBlocks()) {
            if (block == SplittheAtom.TURBINE_CASING.get() || block == SplittheAtom.TURBINE_STEAM_INLET.get()
                    || block == SplittheAtom.TURBINE_STEAM_CHEST.get() || block == SplittheAtom.TURBINE_EXHAUST_HOOD.get()
                    || block == SplittheAtom.TURBINE_STEAM_EXHAUST.get() || block == SplittheAtom.NUCLEAR_BOMB_PART.get()
                    || block == SplittheAtom.ENCASED_REINFORCED_FLUID_PIPE.get() || uraniumOres().contains(block)
                    || rawOres().containsKey(block) || block instanceof EncasedCableBlock
                    || block == SplittheAtom.ENCASED_HEAT_PIPE.get()) {
                continue;
            }
            List<ItemStack> drops = drops(helper, block.defaultBlockState(), new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(drops.stream().anyMatch(stack -> stack.is(block.asItem())),
                    BuiltInRegistries.BLOCK.getKey(block) + " should drop itself, dropped " + drops);
        }
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void everyBlockIsTaggedForAPickaxe(GameTestHelper helper) {
        for (Block block : modBlocks()) {
            BlockState state = block.defaultBlockState();
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            helper.assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE), id + " should be mineable with a pickaxe");
            helper.assertTrue(state.is(BlockTags.NEEDS_STONE_TOOL) || state.is(BlockTags.NEEDS_IRON_TOOL),
                    id + " should need at least a stone tool");
        }
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void uraniumOresDropRawUraniumUnlessSilkTouched(GameTestHelper helper) {
        ItemStack silkTouch = new ItemStack(Items.IRON_PICKAXE);
        silkTouch.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        for (Block block : uraniumOres()) {
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            List<ItemStack> mined = drops(helper, block.defaultBlockState(), new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(mined.stream().anyMatch(stack -> stack.is(SplittheAtom.RAW_URANIUM_ITEM.get())),
                    id + " should drop raw uranium, dropped " + mined);
            List<ItemStack> silked = drops(helper, block.defaultBlockState(), silkTouch);
            helper.assertTrue(silked.stream().anyMatch(stack -> stack.is(block.asItem())),
                    id + " should drop itself to silk touch, dropped " + silked);
        }
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void fluoriteAndZirconiumOresDropRawOreUnlessSilkTouched(GameTestHelper helper) {
        ItemStack silkTouch = new ItemStack(Items.IRON_PICKAXE);
        silkTouch.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.SILK_TOUCH), 1);
        rawOres().forEach((block, item) -> {
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            List<ItemStack> mined = drops(helper, block.defaultBlockState(), new ItemStack(Items.IRON_PICKAXE));
            helper.assertTrue(mined.stream().anyMatch(stack -> stack.is(item))
                            && mined.stream().noneMatch(stack -> stack.is(block.asItem())),
                    id + " should drop " + BuiltInRegistries.ITEM.getKey(item) + ", dropped " + mined);
            List<ItemStack> silked = drops(helper, block.defaultBlockState(), silkTouch);
            helper.assertTrue(silked.stream().anyMatch(stack -> stack.is(block.asItem())),
                    id + " should drop itself to silk touch, dropped " + silked);
        });
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void everyItemAPlayerMakesHasARecipe(GameTestHelper helper) {
        Set<String> notCrafted = Set.of("uranium_ore", "deepslate_uranium_ore", "fluorite_ore", "zirconium_ore",
                "pegmatite", "uranium_bearing_pegmatite", "heavy_mineral_grit", "uraninite_traces",
                "raw_uranium", "raw_fluorite", "raw_zirconium", "uranium_hexafluoride", "nuclear_waste", "unfinished_warhead_part", "music_disc_geiger", "corium");
        var access = helper.getLevel().registryAccess();
        Set<Item> made = new HashSet<>();
        for (var holder : helper.getLevel().getRecipeManager().getRecipes()) {
            made.add(holder.value().getResultItem(access).getItem());
        }
        List<String> missing = new ArrayList<>();
        for (var holder : SplittheAtom.ITEMS.getEntries()) {
            ResourceLocation id = holder.getId();
            if (!notCrafted.contains(id.getPath()) && !made.contains(holder.get())) {
                missing.add(id.toString());
            }
        }
        helper.assertTrue(missing.isEmpty(), "these can't be made in survival: " + missing);
        helper.succeed();
    }

    private static List<Block> uraniumOres() {
        return List.of(SplittheAtom.URANIUM_ORE.get(), SplittheAtom.DEEPSLATE_URANIUM_ORE.get(),
                SplittheAtom.URANIUM_BEARING_PEGMATITE.get());
    }

    private static Map<Block, Item> rawOres() {
        return Map.of(SplittheAtom.FLUORITE_ORE.get(), SplittheAtom.RAW_FLUORITE.get(),
                SplittheAtom.ZIRCONIUM_ORE.get(), SplittheAtom.RAW_ZIRCONIUM.get());
    }

    private static List<ItemStack> drops(GameTestHelper helper, BlockState state, ItemStack tool) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        return Block.getDrops(state, helper.getLevel(), pos, null, null, tool);
    }

    private static List<Block> modBlocks() {
        return SplittheAtom.BLOCKS.getEntries().stream().<Block>map(holder -> holder.get())
                .filter(block -> block.getLootTable() != BuiltInLootTables.EMPTY).toList();
    }
}
