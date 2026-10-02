package net.multyfora.sta.pipe;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class PipeHeatExchangerTest {

    private static ReinforcedTankBlockEntity tankAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockEntity(pos) instanceof ReinforcedTankBlockEntity tank ? tank : null;
    }

    private static ReinforcedFluidPipeBlockEntity pipeAt(GameTestHelper helper, BlockPos absolute) {
        return helper.getLevel().getBlockEntity(absolute) instanceof ReinforcedFluidPipeBlockEntity pipe
                ? pipe
                : null;
    }

    private static boolean near(double value, double expected, double tolerance) {
        return Math.abs(value - expected) <= tolerance;
    }

    private static String celsius(double kelvin) {
        return String.format(java.util.Locale.ROOT, "%.2f", kelvin - WaterPhysics.ZERO_CELSIUS);
    }

    private static void heat(GameTestHelper helper, BlockPos pipe, double kelvin) {
        ServerLevel level = helper.getLevel();
        for (BlockPos at : PipePressure.run(level, helper.absolutePos(pipe), HeatTuning.PIPE_SCAN_BUDGET)) {
            ReinforcedFluidPipeBlockEntity pipeBe = pipeAt(helper, at);
            if (pipeBe != null) {
                pipeBe.setTemperature(kelvin);
            }
        }
    }
    private static ReinforcedTankBlockEntity waterVessel(GameTestHelper helper, BlockPos relative,
            double pressure, double kelvin) {
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        if (tank != null) {
            tank.vesselInventory().fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
            tank.setPressure(pressure);
            tank.setTemperature(kelvin);
        }
        return tank;
    }
    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void onlyTheVesselAboveTheRunIsHeated(GameTestHelper helper) {
        BlockPos under = new BlockPos(0, 1, 1);
        BlockPos alongside = new BlockPos(1, 1, 1);
        BlockPos aboveTheRun = new BlockPos(0, 2, 1);
        BlockPos pastTheRun = new BlockPos(2, 2, 1);
        helper.setBlock(under, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(alongside, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        ReinforcedTankBlockEntity served = waterVessel(helper, aboveTheRun, HeatTuning.AMBIENT_PRESSURE,
                HeatTuning.AMBIENT_TEMPERATURE);
        ReinforcedTankBlockEntity unserved = waterVessel(helper, pastTheRun, HeatTuning.AMBIENT_PRESSURE,
                HeatTuning.AMBIENT_TEMPERATURE);
        helper.assertTrue(served != null && unserved != null, "both vessels exist");
        helper.assertTrue(pipeAt(helper, helper.absolutePos(pastTheRun.below())) == null,
                "the vessel past the end of the run has no pipe underneath it");
        heat(helper, under, 500.0D);
        helper.runAfterDelay(150L, () -> {
            helper.assertTrue(served.getTemperature() > HeatTuning.AMBIENT_TEMPERATURE + 5.0D,
                    "the vessel the run passes under should be warmed, the reading is "
                            + celsius(served.getTemperature()) + " C");
            helper.assertTrue(near(unserved.getTemperature(), HeatTuning.AMBIENT_TEMPERATURE, 1.0D),
                    "a run that only passes nearby is not an exchanger, so the other vessel should be "
                            + "left at " + celsius(unserved.getTemperature()) + " C");
            helper.succeed();
        });
    }
    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void aHotRunUnderAVesselHeatsIt(GameTestHelper helper) {
        BlockPos vessel = new BlockPos(1, 2, 1);
        BlockPos pipe = vessel.below();
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        ReinforcedTankBlockEntity tank = waterVessel(helper, vessel, HeatTuning.AMBIENT_PRESSURE,
                HeatTuning.AMBIENT_TEMPERATURE);
        helper.assertTrue(tank != null, "vessel block entity exists");
        helper.assertTrue(pipeAt(helper, helper.absolutePos(pipe)) != null, "the pipe sits under the vessel");
heat(helper, pipe, 500.0D);

        helper.runAfterDelay(80L, () -> {
            double after = tank.getTemperature();
            helper.assertTrue(after > HeatTuning.AMBIENT_TEMPERATURE + 5.0D,
                    "the vessel should have been heated by the run above it, the reading is "
                            + celsius(after) + " C");
            helper.assertTrue(after <= 500.0D + 0.001D,
                    "and can never end up hotter than the coolant carrying it in, the reading is "
                            + celsius(after) + " C");
            helper.assertTrue(tank.getSteamAmount() == 0,
                    "but nothing should have boiled, heat was still arriving faster than it could be spent, "
                            + "it made " + tank.getSteamAmount() + " mB");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void aPrimaryNoHotterThanTheVesselCannotWarmIt(GameTestHelper helper) {
        BlockPos vessel = new BlockPos(1, 2, 1);
        BlockPos pipe = vessel.below();
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = waterVessel(helper, vessel, HeatTuning.AMBIENT_PRESSURE,
                HeatTuning.AMBIENT_TEMPERATURE);
        helper.assertTrue(tank != null, "vessel block entity exists");

        double boiling = tank.getBoilingPoint();
        helper.assertTrue(boiling > HeatTuning.AMBIENT_TEMPERATURE,
                "the test needs a boiling point above the room, got " + celsius(boiling) + " C");
        tank.setTemperature(boiling);
        heat(helper, pipe, boiling);

        helper.runAfterDelay(200L, () -> {
            helper.assertTrue(tank.getTemperature() <= boiling + 0.001D,
                    "a primary no hotter than the vessel cannot push heat across the wall, the reading "
                            + "climbed to " + celsius(tank.getTemperature()) + " C against "
                            + celsius(boiling) + " C");
            helper.succeed();
        });
    }
    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void theCoolantLeavesAtRoomTemperature(GameTestHelper helper) {
        BlockPos vessel = new BlockPos(1, 3, 1);
        BlockPos under = vessel.below();
        BlockPos corner = new BlockPos(2, 2, 1);
        BlockPos far = new BlockPos(2, 3, 1);
        helper.setBlock(under, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(corner, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(far, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        ReinforcedTankBlockEntity tank = waterVessel(helper, vessel, HeatTuning.AMBIENT_PRESSURE,
                HeatTuning.AMBIENT_TEMPERATURE);
        helper.assertTrue(tank != null, "vessel block entity exists");
        ReinforcedFluidPipeBlockEntity underPipe = pipeAt(helper, helper.absolutePos(under));
        ReinforcedFluidPipeBlockEntity farPipe = pipeAt(helper, helper.absolutePos(far));
        helper.assertTrue(underPipe != null && farPipe != null, "the run reaches the far end");
        heat(helper, under, 500.0D);
        helper.runAfterDelay(150L, () -> {
            helper.assertTrue(tank.getTemperature() > HeatTuning.AMBIENT_TEMPERATURE + 5.0D,
                    "the vessel above the run should have been warmed, the reading is "
                            + celsius(tank.getTemperature()) + " C");
            helper.assertTrue(underPipe.getTemperature() <= tank.getTemperature() + 0.001D,
                    "the coolant must never come out hotter than the vessel it just heated, the run is at "
                            + celsius(underPipe.getTemperature()) + " C against "
                            + celsius(tank.getTemperature()) + " C");
            helper.assertTrue(farPipe.getTemperature() <= HeatTuning.AMBIENT_TEMPERATURE + 0.001D
                            || farPipe.getTemperature() <= tank.getTemperature() + 0.001D,
                    "and what leaves the far end is spent, it is at "
                            + celsius(farPipe.getTemperature()) + " C");
            helper.assertTrue(near(underPipe.getTemperature(), farPipe.getTemperature(), 1.0D),
                    "the run being one stretch of fluid, both ends should have been drained together, "
                            + celsius(underPipe.getTemperature()) + " C against "
                            + celsius(farPipe.getTemperature()) + " C");
            helper.succeed();
        });
    }
    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void heatOnlyEverRunsDownhill(GameTestHelper helper) {
        BlockPos vessel = new BlockPos(1, 2, 1);
        BlockPos pipe = vessel.below();
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        double warm = 350.0D;
        helper.assertTrue(warm < WaterPhysics.boilingPointKelvin(HeatTuning.AMBIENT_PRESSURE),
                "the test vessel has to start below its boiling point to hold still");
        ReinforcedTankBlockEntity tank = waterVessel(helper, vessel, HeatTuning.AMBIENT_PRESSURE, warm);
        helper.assertTrue(tank != null, "vessel block entity exists");
        heat(helper, pipe, warm);
        helper.runAfterDelay(150L, () -> {
            helper.assertTrue(near(tank.getTemperature(), warm, 1.0D),
                    "a vessel must not be heated by its own run, the reading moved to "
                            + celsius(tank.getTemperature()) + " C");
            helper.succeed();
        });
    }
    @GameTest(template = "empty3x3x4")
    public static void anEmptyVesselIsNotHeated(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 2, 1), SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(new BlockPos(1, 2, 1)));
        helper.assertTrue(tank != null, "vessel block entity exists");
        tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);
        helper.assertTrue(!tank.vesselInventory().hasLiquid(), "the vessel starts empty");
        double charge = HeatTuning.PIPE_HEAT_CHARGE_MBT * HeatTuning.TANK_LIQUID_SPECIFIC_HEAT;
        helper.assertTrue(tank.drawHeatFrom(charge, 500.0D) == 0.0D,
                "an empty vessel should take nothing in");
        helper.assertTrue(near(tank.getTemperature(), HeatTuning.AMBIENT_TEMPERATURE, 0.001D),
                "and stay at " + celsius(tank.getTemperature()) + " C");
        tank.vesselInventory().fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        double taken = tank.drawHeatFrom(charge, 500.0D);
        helper.assertTrue(taken > 0.0D, "with water in it the vessel should now take heat in, took " + taken);
        helper.assertTrue(tank.getTemperature() > HeatTuning.AMBIENT_TEMPERATURE,
                "and rise with it, the reading is " + celsius(tank.getTemperature()) + " C");
        helper.succeed();
    }
    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void oneHotVesselMakesPressurisedSteamInAnother(GameTestHelper helper) {
        BlockPos hotVessel = new BlockPos(0, 1, 1);
        BlockPos run = new BlockPos(1, 1, 1);
        BlockPos riser = new BlockPos(2, 1, 1);
        BlockPos coldVessel = new BlockPos(2, 2, 1);
        helper.setBlock(run, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(riser, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        ReinforcedTankBlockEntity from = waterVessel(helper, hotVessel, 2000.0D, 460.0D);
        ReinforcedTankBlockEntity to = waterVessel(helper, coldVessel, HeatTuning.AMBIENT_PRESSURE,
                HeatTuning.AMBIENT_TEMPERATURE);
        helper.assertTrue(from != null && to != null, "both vessels exist");
        helper.assertTrue(from.getTemperature() < from.getBoilingPoint(),
                "the source should be holding below its own boiling point, "
                        + celsius(from.getTemperature()) + " C against "
                        + celsius(from.getBoilingPoint()) + " C");
        helper.runAfterDelay(500L, () -> {
            helper.assertTrue(to.getTemperature() > HeatTuning.AMBIENT_TEMPERATURE + 50.0D,
                    "the vessel the run passes under should be warmed by the one feeding it, it sits at "
                            + celsius(to.getTemperature()) + " C");
            helper.assertTrue(to.getTemperature() > to.getBoilingPoint(),
                    "and it should be well past its own " + celsius(to.getBoilingPoint())
                            + " C mark, it is at " + celsius(to.getTemperature()) + " C");
            helper.assertTrue(to.getSteamAmount() > 0,
                    "so it should be making pressurised steam, holds " + to.getSteamAmount() + " mB");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void aPrimaryLoopKeepsASteamSupplyComing(GameTestHelper helper) {
        BlockPos primaryVessel = new BlockPos(0, 1, 1);
        BlockPos run = new BlockPos(1, 1, 1);
        BlockPos riser = new BlockPos(2, 1, 1);
        BlockPos secondary = new BlockPos(2, 2, 1);
        helper.setBlock(run, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.setBlock(riser, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());

        ReinforcedTankBlockEntity primary = waterVessel(helper, primaryVessel, 3000.0D, 460.0D);
        ReinforcedTankBlockEntity steamGen = waterVessel(helper, secondary, HeatTuning.AMBIENT_PRESSURE,
                HeatTuning.AMBIENT_TEMPERATURE);
        helper.assertTrue(primary != null && steamGen != null, "both vessels exist");
        helper.assertTrue(primary.getTemperature() < primary.getBoilingPoint(),
                "the primary must stay liquid, it is at " + celsius(primary.getTemperature())
                        + " C and boils at " + celsius(primary.getBoilingPoint()) + " C");

        helper.runAfterDelay(500L, () -> {
            int steam = steamGen.getSteamAmount();
            int water = steamGen.vesselInventory().getFluidAmount();
            helper.assertTrue(steam > 0,
                    "a primary loop should boil the secondary off steadily, it has made only " + steam + " mB");
            helper.assertTrue(steamGen.getTemperature() < primary.getTemperature(),
                    "the secondary can never be hotter than the primary feeding it, "
                            + celsius(steamGen.getTemperature()) + " C against "
                            + celsius(primary.getTemperature()) + " C");
            helper.assertTrue(water > 0,
                    "and it should still be generating rather than having boiled dry, "
                            + water + " mB of water left");
            helper.assertTrue(steamGen.getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "having built pressure as it steamed, it is at " + steamGen.getPressure() + " kPa");
            double toMark = steamGen.getTemperature() - steamGen.getBoilingPoint();
            double toPrimary = primary.getTemperature() - steamGen.getTemperature();
            helper.assertTrue(toMark < toPrimary * 0.25D,
                    "and throttled against the mark that pressure bought it, "
                            + celsius(steamGen.getTemperature()) + " C sits "
                            + celsius(toMark) + " C above a " + celsius(steamGen.getBoilingPoint())
                            + " C mark and " + celsius(toPrimary) + " C below the primary");
            helper.succeed();
        });
    }
}
