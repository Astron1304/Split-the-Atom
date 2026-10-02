package net.multyfora.sta.heat;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class WaterBodyEvaporationTest {

    private static final long EVAPORATE_BY_TICK = HeatTuning.BOIL_DURATION_TICKS + 300L;

    private static BlockPos sealedPool(GameTestHelper helper) {
        BlockState shell = Blocks.STONE.defaultBlockState();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(new BlockPos(x, 1, z), shell);
                helper.setBlock(new BlockPos(x, 3, z), shell);
                if (x != 1 || z != 1) {
                    helper.setBlock(new BlockPos(x, 2, z), shell);
                }
            }
        }
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.WATER.defaultBlockState());
        return helper.absolutePos(new BlockPos(1, 2, 1));
    }

    private static boolean onRecord(ServerLevel level, BlockPos pos) {
        for (WaterBody body : WaterBodySavedData.get(level).getBodies()) {
            if (body.getFluid() == Fluids.WATER && body.contains(pos)) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aBodyLeftAtRoomTemperatureStaysWhereItIs(GameTestHelper helper) {
        BlockPos pool = sealedPool(helper);
        ServerLevel level = helper.getLevel();

        WaterHeat.heat(level, pool, 0.0D, result -> {
        });

        helper.runAfterDelay(EVAPORATE_BY_TICK, () -> {
            helper.assertTrue(!level.getFluidState(pool).isEmpty(),
                    "water left at room temperature should never boil away");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aBodyTakenPastBoilingEvaporatesAway(GameTestHelper helper) {
        BlockPos pool = sealedPool(helper);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(!level.getFluidState(pool).isEmpty(), "the pool starts out full of water");

        WaterHeat.heat(level, pool, HeatTuning.MAX_TEMPERATURE, result -> {
        });

        helper.runAfterDelay(EVAPORATE_BY_TICK, () -> {
            helper.assertTrue(level.getFluidState(pool).isEmpty(),
                    "a body heated past " + celsius(HeatTuning.BOILING_POINT)
                            + " C should have boiled off entirely, still holds "
                            + level.getFluidState(pool).getType());
            helper.assertTrue(!onRecord(level, pool),
                    "and should not still be on record once the water has gone");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aBodyWhoseWaterIsGoneIsForgotten(GameTestHelper helper) {
        BlockPos pool = sealedPool(helper);
        ServerLevel level = helper.getLevel();

        WaterHeat.heat(level, pool, 0.0D, result -> {
        });

        helper.runAfterDelay(120L, () -> {
            helper.assertTrue(onRecord(level, pool), "the pool should be on record as a body");
            level.setBlock(pool, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });

        helper.runAfterDelay(420L, () -> {
            helper.assertTrue(level.getFluidState(pool).isEmpty(), "the pool should stay drained");
            helper.assertTrue(!onRecord(level, pool),
                    "a body with nothing left to describe should have been dropped");
            helper.succeed();
        });
    }

    private static String celsius(double kelvin) {
        return String.format(java.util.Locale.ROOT, "%.2f", kelvin - WaterPhysics.ZERO_CELSIUS);
    }
}