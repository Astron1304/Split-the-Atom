package net.multyfora.sta;

import java.util.List;

import net.multyfora.sta.turbine.SmallTurbineBlock;
import net.multyfora.sta.turbine.TurbineCasing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class BlockLootTest {

    @GameTest(template = "empty3x3x4")
    public static void everyBlockDropsItselfToAPickaxe(GameTestHelper helper) {
        for (Block block : modBlocks()) {
            if (block == SplittheAtom.TURBINE_CASING_STRUCTURE.get()) {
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
    public static void encasedTurbinesGiveTheirCasingBack(GameTestHelper helper) {
        for (Block block : List.<Block>of(SplittheAtom.SMALL_TURBINE.get(), SplittheAtom.BIG_TURBINE.get())) {
            BlockState bare = block.defaultBlockState();
            BlockState encased = bare.setValue(SmallTurbineBlock.CASING, TurbineCasing.SMALL);
            ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
            helper.assertTrue(drops(helper, bare, pickaxe).stream()
                    .noneMatch(stack -> stack.is(SplittheAtom.STEEL_CASING_ITEM.get())),
                    "a bare turbine should not drop a casing");
            helper.assertTrue(drops(helper, encased, pickaxe).stream()
                    .anyMatch(stack -> stack.is(SplittheAtom.STEEL_CASING_ITEM.get())),
                    "an encased " + BuiltInRegistries.BLOCK.getKey(block) + " should drop its casing");
        }
        helper.succeed();
    }

    private static List<ItemStack> drops(GameTestHelper helper, BlockState state, ItemStack tool) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        return Block.getDrops(state, helper.getLevel(), pos, null, null, tool);
    }

    private static List<Block> modBlocks() {
        return SplittheAtom.BLOCKS.getEntries().stream().<Block>map(holder -> holder.get()).toList();
    }
}
