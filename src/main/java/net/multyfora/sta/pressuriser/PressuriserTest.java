package net.multyfora.sta.pressuriser;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.pipe.PipePressure;
import net.multyfora.sta.pipe.ReinforcedFluidPipeBlockEntity;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class PressuriserTest {

    private static ReinforcedFluidPipeBlockEntity pipeAt(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(relative))
                instanceof ReinforcedFluidPipeBlockEntity pipe
                        ? pipe
                        : null;
    }

    private static ReinforcedTankBlockEntity tankAt(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(relative))
                instanceof ReinforcedTankBlockEntity tank
                        ? tank
                        : null;
    }

    public static void place(GameTestHelper helper, BlockPos lower, Direction motorSide, int rpm) {
        BlockState state = SplittheAtom.PRESSURISER.get().defaultBlockState()
                .setValue(PressuriserBlock.HORIZONTAL_AXIS, motorSide.getAxis());
        helper.setBlock(lower, state);
        helper.setBlock(lower.above(), state.setValue(PressuriserBlock.HALF, DoubleBlockHalf.UPPER));
        BlockPos motor = lower.above().relative(motorSide);
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, motorSide.getOpposite()));
        setSpeed(helper, lower, motorSide, rpm);
    }

    public static void setSpeed(GameTestHelper helper, BlockPos lower, Direction motorSide, int rpm) {
        ((CreativeMotorBlockEntity) helper.getBlockEntity(lower.above().relative(motorSide)))
                .generatedSpeed.setValue(rpm);
    }

    public static PressuriserBlockEntity at(GameTestHelper helper, BlockPos lower) {
        return helper.getBlockEntity(lower.above()) instanceof PressuriserBlockEntity pressuriser ? pressuriser : null;
    }

    private static String celsius(double kelvin) {
        return String.format(java.util.Locale.ROOT, "%.2f", kelvin - WaterPhysics.ZERO_CELSIUS);
    }

    private static final int RPM = (int) HeatTuning.PRESSURISER_REFERENCE_RPM;
    private static final long ONE_STEP_TICKS = HeatTuning.PRESSURISER_INTERVAL * 2L + 20L;
    private static final long STOCK_PIPE_TICKS = HeatTuning.PRESSURISER_INTERVAL
            * (long) Math.ceil((HeatTuning.PIPE_MAX_PRESSURE - HeatTuning.AMBIENT_PRESSURE)
                    / HeatTuning.PRESSURISER_GAIN)
            + 60L;

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void aPressuriserChargesThePipeItTouches(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(0, 1, 1);
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, RPM);

        ReinforcedFluidPipeBlockEntity pipeBe = pipeAt(helper, pipe);
        helper.assertTrue(pipeBe != null, "the pipe exists");
        helper.assertTrue(near(pipeBe.getPressure(), HeatTuning.AMBIENT_PRESSURE, 1.0E-6D),
                "and starts at ambient, reading " + pipeBe.getPressure());

        helper.runAfterDelay(ONE_STEP_TICKS, () -> {
            helper.assertTrue(pipeBe.getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "the run should have been pushed up, it is at " + pipeBe.getPressure() + " kPa");
            helper.assertTrue(pipeBe.getPressure() <= HeatTuning.AMBIENT_PRESSURE
                    + HeatTuning.PRESSURISER_GAIN * 3.0D,
                    "and by roughly one step's worth per interval rather than all at once, it is at "
                            + pipeBe.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void theWholeRunIsRaisedNotJustTheBlockItTouches(GameTestHelper helper) {
        BlockPos first = new BlockPos(0, 1, 1);
        BlockPos middle = new BlockPos(1, 1, 1);
        BlockPos far = new BlockPos(2, 1, 1);
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        for (BlockPos at : new BlockPos[] {first, middle, far}) {
            helper.setBlock(at, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        }
        place(helper, pressuriser, Direction.NORTH, RPM);

        ReinforcedFluidPipeBlockEntity firstBe = pipeAt(helper, first);
        ReinforcedFluidPipeBlockEntity farBe = pipeAt(helper, far);
        helper.assertTrue(firstBe != null && farBe != null, "both ends of the run exist");

        helper.runAfterDelay(ONE_STEP_TICKS, () -> {
            helper.assertTrue(farBe.getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "the far end of the run should be raised too, it is at " + farBe.getPressure() + " kPa");
            helper.assertTrue(near(firstBe.getPressure(), farBe.getPressure(), 1.0E-6D),
                    "and a pressuriser charges the whole run to the same pressure, "
                            + firstBe.getPressure() + " against " + farBe.getPressure());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void aVesselOnTheRunIsChargedToo(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(0, 1, 1);
        BlockPos middle = new BlockPos(1, 1, 1);
        BlockPos riser = new BlockPos(2, 1, 1);
        BlockPos vessel = new BlockPos(2, 2, 1);
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        for (BlockPos at : new BlockPos[] {pipe, middle, riser}) {
            helper.setBlock(at, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        }
        helper.setBlock(vessel, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, RPM);

        ReinforcedTankBlockEntity tank = tankAt(helper, vessel);
        helper.assertTrue(tank != null, "the vessel exists");
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);

        helper.runAfterDelay(ONE_STEP_TICKS, () -> {
            helper.assertTrue(tank.getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "a vessel on the run should have been charged, it is at " + tank.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void flatOutItBurstsTheTankUnderIt(GameTestHelper helper) {
        BlockPos vessel = new BlockPos(1, 1, 1);
        BlockPos pressuriser = new BlockPos(1, 2, 1);
        helper.setBlock(vessel, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, 256);
        helper.assertTrue(PressuriserBlockEntity.targetFor(256.0F) > HeatTuning.TANK_MAX_PRESSURE,
                "full speed should ask for more than a tank is rated for");

        helper.succeedWhen(() -> helper.assertTrue(helper.getBlockState(vessel).isAir(),
                "the tank should have burst once the pressuriser pushed it past "
                        + Math.round(HeatTuning.TANK_MAX_PRESSURE) + " kPa"));
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void oneWithNoPipeAttachedDoesNothing(GameTestHelper helper) {
        BlockPos pressuriser = new BlockPos(1, 2, 1);
        place(helper, pressuriser, Direction.NORTH, RPM);
        helper.assertTrue(at(helper, pressuriser) != null, "the block entity lives in the upper half");

        helper.runAfterDelay(ONE_STEP_TICKS, () -> {
            helper.assertTrue(helper.getBlockState(pressuriser).is(SplittheAtom.PRESSURISER.get())
                            && helper.getBlockState(pressuriser.above()).is(SplittheAtom.PRESSURISER.get()),
                    "and both halves should still be standing after all that, having done nothing");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void aStockPipeRunGivesWay(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(0, 1, 1);
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        helper.setBlock(pipe, AllBlocks.FLUID_PIPE.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, RPM);
        helper.assertTrue(PipePressure.isPipe(helper.getBlockState(pipe)), "the stock pipe was placed");

        helper.runAfterDelay(STOCK_PIPE_TICKS, () -> {
            helper.assertTrue(!PipePressure.isPipe(helper.getBlockState(pipe)),
                    "stock pipe should have burst under a pressuriser, holds "
                            + helper.getBlockState(pipe).getBlock().getDescriptionId());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aClosedVesselPressurisesItselfAsItSteams(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        ReinforcedTankBlockEntity tank = tankAt(helper, relative);
        helper.assertTrue(tank != null, "the vessel exists");

        tank.vesselInventory().fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(400.0D);
        helper.assertTrue(tank.isBoiling(),
                "127 C is past the " + celsius(tank.getBoilingPoint()) + " C mark at ambient");

        helper.runAfterDelay(400L, () -> {
            helper.assertTrue(tank.getSteamAmount() > 0,
                    "it should have made steam, holds " + tank.getSteamAmount() + " mB");
            helper.assertTrue(tank.getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "and the pressure should have gone up with it, reading " + tank.getPressure() + " kPa");
            helper.assertTrue(tank.getBoilingPoint() > WaterPhysics.ZERO_CELSIUS + 100.0D,
                    "which should have lifted its own mark, now " + celsius(tank.getBoilingPoint()) + " C");
            helper.assertTrue(tank.getPressure() - HeatTuning.AMBIENT_PRESSURE
                    <= HeatTuning.TANK_STEAM_PRESSURE_GAIN * tank.getSteamAmount() + 1.0E-6D,
                    "and the pressure is accounted for by the " + tank.getSteamAmount() + " mB of steam, reads "
                            + tank.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 400)
    public static void chargingARunDoesNotHeatIt(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(0, 1, 1);
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, RPM);

        ReinforcedFluidPipeBlockEntity pipeBe = pipeAt(helper, pipe);
        helper.assertTrue(pipeBe != null, "the pipe exists");
        double before = pipeBe.getTemperature();

        helper.runAfterDelay(ONE_STEP_TICKS, () -> {
            helper.assertTrue(near(pipeBe.getTemperature(), before, 1.0D),
                    "pressure and heat are separate, the run should be at " + pipeBe.getTemperature()
                            + " K having been at " + before);
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void aPressureOnARunIsHeldRatherThanDerived(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(0, 1, 1);
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, RPM);
        ReinforcedFluidPipeBlockEntity pipeBe = pipeAt(helper, pipe);
        helper.assertTrue(pipeBe != null, "the pipe exists");

        helper.runAfterDelay(ONE_STEP_TICKS, () -> {
            double charged = pipeBe.getPressure();
            helper.assertTrue(charged > HeatTuning.AMBIENT_PRESSURE,
                    "it should have been charged, it is at " + charged + " kPa");
            helper.setBlock(pressuriser, Blocks.AIR.defaultBlockState());
            double held = pipeBe.getPressure();
            helper.runAfterDelay(HeatTuning.PIPE_SCAN_INTERVAL * 3L + 40L, () -> {
                helper.assertTrue(near(pipeBe.getPressure(), held, 1.0E-6D),
                        "a run with no vessel and no pressuriser should keep the pressure it was given, "
                                + "reading " + pipeBe.getPressure() + " kPa against " + held);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void withoutRotationItBuildsNoPressure(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(0, 1, 1);
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, 0);
        ReinforcedFluidPipeBlockEntity pipeBe = pipeAt(helper, pipe);

        helper.runAfterDelay(ONE_STEP_TICKS * 2L, () -> {
            helper.assertTrue(near(at(helper, pressuriser).getPressure(), HeatTuning.AMBIENT_PRESSURE, 1.0E-6D),
                    "a still shaft compresses nothing, it reads " + at(helper, pressuriser).getPressure() + " kPa");
            helper.assertTrue(near(pipeBe.getPressure(), HeatTuning.AMBIENT_PRESSURE, 1.0E-6D),
                    "and the run stays at ambient, reading " + pipeBe.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void aFasterShaftSetsAHigherPressure(GameTestHelper helper) {
        double slow = PressuriserBlockEntity.targetFor(32.0F);
        double fast = PressuriserBlockEntity.targetFor(128.0F);
        helper.assertTrue(fast > slow, "128 rpm should aim higher than 32 rpm, " + fast + " against " + slow);
        helper.assertTrue(near(PressuriserBlockEntity.targetFor(0.0F), HeatTuning.AMBIENT_PRESSURE, 1.0E-6D),
                "and a still shaft aims at ambient");
        helper.assertTrue(near(PressuriserBlockEntity.targetFor(-256.0F), HeatTuning.PRESSURISER_MAX_PRESSURE, 1.0E-6D),
                "and full speed either way round reaches the rating");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void itSettlesAtThePressureItsSpeedSets(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(0, 1, 1);
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, 64);
        ReinforcedFluidPipeBlockEntity pipeBe = pipeAt(helper, pipe);
        double target = PressuriserBlockEntity.targetFor(64.0F);

        helper.runAfterDelay(400L, () -> {
            PressuriserBlockEntity be = at(helper, pressuriser);
            helper.assertTrue(near(be.getPressure(), target, 1.0E-6D),
                    "at 64 rpm it should hold " + target + " kPa, it holds " + be.getPressure());
            helper.assertTrue(near(pipeBe.getPressure(), target, 1.0E-6D),
                    "and so should the run below it, reading " + pipeBe.getPressure() + " kPa");
            helper.assertTrue(!be.isVenting(), "holding steady it lets nothing out");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void slowingTheShaftVentsTheRunDown(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(0, 1, 1);
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, 128);
        ReinforcedFluidPipeBlockEntity pipeBe = pipeAt(helper, pipe);
        boolean[] slowed = { false };
        boolean[] ventedClimbing = { false };
        boolean[] ventedFalling = { false };
        helper.onEachTick(() -> {
            PressuriserBlockEntity be = at(helper, pressuriser);
            if (be != null && be.isVenting()) {
                (slowed[0] ? ventedFalling : ventedClimbing)[0] = true;
            }
        });

        helper.runAfterDelay(300L, () -> {
            PressuriserBlockEntity be = at(helper, pressuriser);
            double high = be.getPressure();
            helper.assertTrue(high > PressuriserBlockEntity.targetFor(32.0F),
                    "at 128 rpm it should have climbed well up, it is at " + high + " kPa");
            helper.assertTrue(!ventedClimbing[0], "and climbing it vented nothing");
            slowed[0] = true;
            setSpeed(helper, pressuriser, Direction.NORTH, 32);
            helper.runAfterDelay(400L, () -> {
                double low = PressuriserBlockEntity.targetFor(32.0F);
                helper.assertTrue(ventedFalling[0], "dropping its pressure it should have vented steam");
                helper.assertTrue(near(be.getPressure(), low, 1.0D),
                        "and come down to the 32 rpm set point of " + low + " kPa, it is at " + be.getPressure());
                helper.assertTrue(near(pipeBe.getPressure(), be.getPressure(), 1.0D),
                        "taking the run down with it, the pipe reads " + pipeBe.getPressure() + " kPa");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void onlyTheBottomTakesAPipe(GameTestHelper helper) {
        BlockPos pressuriser = new BlockPos(0, 2, 1);
        BlockPos beside = new BlockPos(1, 2, 1);
        BlockPos above = new BlockPos(1, 3, 1);
        helper.setBlock(beside, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(above, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        place(helper, pressuriser, Direction.NORTH, 128);
        ReinforcedFluidPipeBlockEntity besideBe = pipeAt(helper, beside);
        ReinforcedFluidPipeBlockEntity aboveBe = pipeAt(helper, above);

        helper.runAfterDelay(ONE_STEP_TICKS * 2L, () -> {
            helper.assertTrue(at(helper, pressuriser).getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "the pressuriser itself is spinning up");
            helper.assertTrue(near(besideBe.getPressure(), HeatTuning.AMBIENT_PRESSURE, 1.0E-6D)
                            && near(aboveBe.getPressure(), HeatTuning.AMBIENT_PRESSURE, 1.0E-6D),
                    "but pipes against its sides are not part of its system, reading " + besideBe.getPressure()
                            + " and " + aboveBe.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void breakingEitherHalfTakesTheOtherWithIt(GameTestHelper helper) {
        BlockPos lower = new BlockPos(0, 2, 1);
        place(helper, lower, Direction.NORTH, 0);
        helper.setBlock(lower.above(), Blocks.AIR.defaultBlockState());
        helper.assertTrue(helper.getBlockState(lower).isAir(), "the lower half goes with the upper");
        place(helper, lower, Direction.NORTH, 0);
        helper.setBlock(lower, Blocks.AIR.defaultBlockState());
        helper.assertTrue(helper.getBlockState(lower.above()).isAir(), "and the upper half goes with the lower");
        helper.succeed();
    }

    private static boolean near(double value, double expected, double tolerance) {
        return Math.abs(value - expected) <= tolerance;
    }
}