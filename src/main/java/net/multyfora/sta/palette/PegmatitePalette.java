package net.multyfora.sta.palette;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import com.simibubi.create.content.decoration.palettes.ConnectedPillarBlock;
import com.simibubi.create.content.decoration.palettes.LayeredBlock;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class PegmatitePalette {

    private static final List<DeferredItem<BlockItem>> TAB_ORDER = new ArrayList<>();

    public static final DeferredBlock<Block> CUT = block("cut_pegmatite", Block::new);
    public static final DeferredBlock<StairBlock> CUT_STAIRS = stairs("cut_pegmatite_stairs", CUT);
    public static final DeferredBlock<SlabBlock> CUT_SLAB = slab("cut_pegmatite_slab");
    public static final DeferredBlock<WallBlock> CUT_WALL = wall("cut_pegmatite_wall");

    public static final DeferredBlock<Block> POLISHED = block("polished_cut_pegmatite", Block::new);
    public static final DeferredBlock<StairBlock> POLISHED_STAIRS = stairs("polished_cut_pegmatite_stairs", POLISHED);
    public static final DeferredBlock<SlabBlock> POLISHED_SLAB = slab("polished_cut_pegmatite_slab");
    public static final DeferredBlock<WallBlock> POLISHED_WALL = wall("polished_cut_pegmatite_wall");

    public static final DeferredBlock<Block> BRICKS = block("cut_pegmatite_bricks", Block::new);
    public static final DeferredBlock<StairBlock> BRICK_STAIRS = stairs("cut_pegmatite_brick_stairs", BRICKS);
    public static final DeferredBlock<SlabBlock> BRICK_SLAB = slab("cut_pegmatite_brick_slab");
    public static final DeferredBlock<WallBlock> BRICK_WALL = wall("cut_pegmatite_brick_wall");

    public static final DeferredBlock<Block> SMALL_BRICKS = block("small_pegmatite_bricks", Block::new);
    public static final DeferredBlock<StairBlock> SMALL_BRICK_STAIRS = stairs("small_pegmatite_brick_stairs", SMALL_BRICKS);
    public static final DeferredBlock<SlabBlock> SMALL_BRICK_SLAB = slab("small_pegmatite_brick_slab");
    public static final DeferredBlock<WallBlock> SMALL_BRICK_WALL = wall("small_pegmatite_brick_wall");

    public static final DeferredBlock<LayeredBlock> LAYERED = block("layered_pegmatite", LayeredBlock::new);
    public static final DeferredBlock<ConnectedPillarBlock> PILLAR = block("pegmatite_pillar", ConnectedPillarBlock::new);

    private PegmatitePalette() {
    }

    public static void init() {
    }

    public static void addToTab(CreativeModeTab.Output output) {
        for (DeferredItem<BlockItem> item : TAB_ORDER) {
            output.accept(item.get());
        }
    }

    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.GRANITE).mapColor(MapColor.TERRACOTTA_WHITE);
    }

    private static <B extends Block> DeferredBlock<B> block(String name,
            Function<BlockBehaviour.Properties, B> factory) {
        return withItem(SplittheAtom.BLOCKS.register(name, () -> factory.apply(properties())));
    }

    private static DeferredBlock<StairBlock> stairs(String name, Supplier<? extends Block> base) {
        return withItem(SplittheAtom.BLOCKS.register(name,
                () -> new StairBlock(base.get().defaultBlockState(), properties())));
    }

    private static DeferredBlock<SlabBlock> slab(String name) {
        return withItem(SplittheAtom.BLOCKS.register(name, () -> new SlabBlock(properties())));
    }

    private static DeferredBlock<WallBlock> wall(String name) {
        return withItem(SplittheAtom.BLOCKS.register(name, () -> new WallBlock(properties().forceSolidOn())));
    }

    private static <B extends Block> DeferredBlock<B> withItem(DeferredBlock<B> block) {
        TAB_ORDER.add(SplittheAtom.ITEMS.registerSimpleBlockItem(block));
        return block;
    }
}
