package net.multyfora.sta.siren;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class SirenTest {

    private static final String TEMPLATE = "empty16x32x16";

    private static SirenPoleBlock.Part part(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(SirenPoleBlock.PART);
    }

    @GameTest(template = TEMPLATE)
    public static void polesJoinIntoOneMast(GameTestHelper helper) {
        BlockState pole = Sirens.POLE.get().defaultBlockState();
        BlockPos base = new BlockPos(4, 1, 4);
        for (int y = 0; y < 3; y++) {
            helper.setBlock(base.above(y), pole);
        }
        BlockPos lone = new BlockPos(10, 1, 10);
        helper.setBlock(lone, pole);
        helper.setBlock(base.above(3), Sirens.SIREN.get().defaultBlockState());
        helper.succeedIf(() -> {
            helper.assertTrue(part(helper, base) == SirenPoleBlock.Part.BOTTOM, "foot of the mast");
            helper.assertTrue(part(helper, base.above()) == SirenPoleBlock.Part.MIDDLE, "middle of the mast");
            helper.assertTrue(part(helper, base.above(2)) == SirenPoleBlock.Part.MIDDLE, "siren seat");
            helper.assertTrue(part(helper, lone) == SirenPoleBlock.Part.SINGLE, "lone pole");
            helper.setBlock(base.above(3), Blocks.AIR.defaultBlockState());
            helper.assertTrue(part(helper, base.above(2)) == SirenPoleBlock.Part.TOP, "capped once the siren is gone");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void armedBombNearbySoundsTheAlert(GameTestHelper helper) {
        BlockPos siren = new BlockPos(4, 1, 4);
        helper.setBlock(siren, Sirens.SIREN.get().defaultBlockState());
        ServerLevel level = helper.getLevel();
        Vec3 bomb = Vec3.atCenterOf(helper.absolutePos(siren)).add(90.0D, 0.0D, 0.0D);
        helper.runAtTickTime(1, () -> NukeWarnings.report(level, bomb, 20.0D, NukeWarnings.HOLD_TICKS));
        helper.succeedWhen(() -> {
            BlockState state = helper.getBlockState(siren);
            helper.assertTrue(state.getValue(SirenBlock.ALERT), "siren on alert");
            helper.assertTrue(state.getValue(SirenBlock.ACTIVE), "siren sounding");
            helper.assertTrue(level.getSignal(helper.absolutePos(siren), Direction.WEST) == 15,
                    "alert gives a redstone signal");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void redstoneSoundsATestWithoutAnAlert(GameTestHelper helper) {
        BlockPos siren = new BlockPos(4, 1, 4);
        helper.setBlock(siren, Sirens.SIREN.get().defaultBlockState());
        helper.setBlock(siren.west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.succeedWhen(() -> {
            BlockState state = helper.getBlockState(siren);
            helper.assertTrue(state.getValue(SirenBlock.ACTIVE), "siren sounding");
            helper.assertTrue(state.getValue(SirenBlock.POWERED), "siren powered");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void warningsLapseWhenNoLongerReported(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 far = Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)).add(0.0D, 0.0D, 250000.0D);
        NukeWarnings.report(level, far, 2000.0D, 20);
        helper.assertTrue(NukeWarnings.nearest(level, far.add(600.0D, 0.0D, 0.0D)) != null,
                "a 2 Mt warning reaches 600 blocks");
        helper.assertTrue(NukeWarnings.nearest(level, far.add(3000.0D, 0.0D, 0.0D)) == null,
                "but not 3000 blocks");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(NukeWarnings.nearest(level, far) == null, "warning lapsed");
            helper.succeed();
        });
    }
}
