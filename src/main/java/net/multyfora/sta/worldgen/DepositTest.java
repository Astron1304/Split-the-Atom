package net.multyfora.sta.worldgen;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class DepositTest {

    private static final ResourceKey<ConfiguredFeature<?, ?>> URANIUM_DEPOSIT = deposit("uranium_deposit");
    private static final ResourceKey<ConfiguredFeature<?, ?>> FLUORITE_DEPOSIT = deposit("fluorite_deposit");
    private static final ResourceKey<ConfiguredFeature<?, ?>> ZIRCONIUM_DEPOSIT = deposit("zirconium_deposit");
    private static final int SEEDS = 40;
    private static final int HALF = 7;
    private static final BlockPos CENTRE = new BlockPos(8, 9, 8);

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void uraniumDepositsHoldEightToTwentyBlocks(GameTestHelper helper) {
        sizesStayInRange(helper, URANIUM_DEPOSIT, Blocks.STONE, SplittheAtom.URANIUM_ORE.get(), 8, 20);
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void uraniumDepositsTurnDeepslateIntoDeepslateOre(GameTestHelper helper) {
        sizesStayInRange(helper, URANIUM_DEPOSIT, Blocks.DEEPSLATE, SplittheAtom.DEEPSLATE_URANIUM_ORE.get(), 8, 20);
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void fluoriteDepositsHoldSixToFourteenBlocks(GameTestHelper helper) {
        sizesStayInRange(helper, FLUORITE_DEPOSIT, Blocks.STONE, SplittheAtom.FLUORITE_ORE.get(), 6, 14);
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void zirconiumDepositsHoldFourToTenBlocks(GameTestHelper helper) {
        sizesStayInRange(helper, ZIRCONIUM_DEPOSIT, Blocks.STONE, SplittheAtom.ZIRCONIUM_ORE.get(), 4, 10);
    }

    private static ResourceKey<ConfiguredFeature<?, ?>> deposit(String name) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE,
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, name));
    }

    private static void sizesStayInRange(GameTestHelper helper, ResourceKey<ConfiguredFeature<?, ?>> key, Block rock,
            Block ore, int min, int max) {
        ServerLevel level = helper.getLevel();
        ConfiguredFeature<?, ?> deposit = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .getOrThrow(key);
        int smallest = Integer.MAX_VALUE;
        int largest = 0;
        for (int seed = 0; seed < SEEDS; seed++) {
            fill(helper, rock.defaultBlockState());
            deposit.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed),
                    helper.absolutePos(CENTRE));
            int count = count(helper, ore);
            smallest = Math.min(smallest, count);
            largest = Math.max(largest, count);
            helper.assertTrue(count >= min && count <= max, "seed " + seed + " grew " + count + " ore blocks");
        }
        helper.assertTrue(largest > smallest, "deposit sizes should vary, all were " + smallest);
        helper.succeed();
    }

    private static void fill(GameTestHelper helper, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(CENTRE.offset(-HALF, -HALF, -HALF),
                CENTRE.offset(HALF, HALF, HALF))) {
            helper.setBlock(pos, state);
        }
    }

    private static int count(GameTestHelper helper, Block ore) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(CENTRE.offset(-HALF, -HALF, -HALF),
                CENTRE.offset(HALF, HALF, HALF))) {
            if (helper.getBlockState(pos).is(ore)) {
                count++;
            }
        }
        return count;
    }
}
