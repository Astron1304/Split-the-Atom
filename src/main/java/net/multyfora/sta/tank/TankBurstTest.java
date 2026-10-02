package net.multyfora.sta.tank;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class TankBurstTest {

    @GameTest(template = "empty3x3x4")
    public static void pressureAtTheRatingIsHeld(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");

        tank.setPressure(HeatTuning.TANK_MAX_PRESSURE);
        helper.assertTrue(!tank.isRemoved(),
                "asking for exactly the rating is not overpressure, it should still be standing");

        helper.runAfterDelay(40L, () -> {
            helper.assertTrue(helper.getBlockState(relative).is(SplittheAtom.REINFORCED_TANK.get()),
                    "a vessel sitting at its rating should keep standing, reading "
                            + helper.getBlockState(relative));
            helper.assertTrue(Math.abs(tank.getPressure() - HeatTuning.TANK_MAX_PRESSURE) < 1.0E-6D,
                    "and holding exactly what it was given, reading " + tank.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void pressurePastTheRatingBurstsTheAssembly(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 1, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(relative.above(), SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(relative.above(2), Blocks.COBBLESTONE.defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "the controller of the column exists");
        helper.assertTrue(tank.getHeight() == 2, "the column should have merged into one vessel");

        tank.setPressure(HeatTuning.TANK_MAX_PRESSURE + 1.0D);
        helper.assertTrue(tank.isRemoved(), "one kPa over the rating should have burst the vessel");

        helper.runAfterDelay(1L, () -> {
            helper.assertTrue(helper.getBlockState(relative).isAir(),
                    "every block of the assembly should be gone, still reading "
                            + helper.getBlockState(relative));
            helper.assertTrue(helper.getBlockState(relative.above()).isAir(),
                    "including the one stacked on top of the controller, still reading "
                            + helper.getBlockState(relative.above()));
            helper.assertTrue(helper.getBlockState(relative.above(2)).is(Blocks.COBBLESTONE),
                    "the blast is the vessel's own, it should have left the block beside it alone, reading "
                            + helper.getBlockState(relative.above(2)));
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void steamSqueezedPastTheRatingBurstsIt(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");

        tank.getVesselTank().fill(new FluidStack(Fluids.WATER, tank.getVesselTank().getCapacity()),
                FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.TANK_MAX_PRESSURE);
        tank.setTemperature(HeatTuning.MAX_TEMPERATURE);

        helper.runAfterDelay(HeatTuning.TANK_BOIL_ONSET_TICKS + 40L, () -> {
            helper.assertTrue(helper.getBlockState(relative).isAir(),
                    "steam with nowhere to go should have taken the vessel over its rating, reading "
                            + helper.getBlockState(relative));
            helper.succeed();
        });
    }

    private static ReinforcedTankBlockEntity tankAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockEntity(pos) instanceof ReinforcedTankBlockEntity tank ? tank : null;
    }
}
