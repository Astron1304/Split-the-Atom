package net.multyfora.sta.tank;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.fluids.FlowSource;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.ICapabilityProvider;

import net.createmod.catnip.math.BlockFace;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class ReinforcedTankConnectionTest {

    @GameTest(template = "empty3x3x4")
    public static void tanksMergeVertically(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 1, 1);
        BlockPos base = helper.absolutePos(relative);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(relative.above(), SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        var state = helper.getLevel().getBlockState(base);
        var beType = SplittheAtom.REINFORCED_TANK_ENTITY.get();
        helper.assertTrue(state.is(SplittheAtom.REINFORCED_TANK.get()),
                "diagnostics: state=" + state + " expected sta:reinforced_tank");

        ReinforcedTankBlockEntity lower = tankAt(helper, base);
        ReinforcedTankBlockEntity upper = tankAt(helper, base.above());
        helper.assertTrue(lower != null, "bottom tank block entity exists");
        helper.assertTrue(upper != null, "top tank block entity exists");

        helper.assertTrue(lower.isController(),
                "the bottom tank should be the controller of the assembly");
        helper.assertTrue(upper.getControllerBE() == lower,
                "the top tank should point at the same controller as the bottom one");
        helper.assertTrue(lower.getHeight() == 2,
                "the merged tank should be 2 blocks tall, got " + lower.getHeight());

        lower.setPressure(1000.0D);
        upper.setTemperature(473.15D);
        helper.assertTrue(upper.getPressure() == 1000.0D,
                "pressure set on the controller should be visible from the top tank");
        helper.assertTrue(Math.abs(upper.getTemperature() - 473.15D) < 1.0E-6D,
                "temperature set on the controller should be visible from the top tank");

        helper.succeed();
    }

    private static final long FULL_BOIL_TICKS = HeatTuning.TANK_BOIL_ONSET_TICKS
            + (long) Math.ceil(8000.0D / HeatTuning.TANK_BOIL_RATE_MBT_PER_TICK);

    private static final int CONDENSE_PARCEL = 200;
    private static final long FULL_CONDENSE_TICKS = HeatTuning.TANK_CONDENSE_ONSET_TICKS
            + (long) Math.ceil(CONDENSE_PARCEL / HeatTuning.TANK_CONDENSE_RATE_MBT_PER_TICK) + 200L;

    @GameTest(template = "empty3x3x4", timeoutTicks = 1500)
    public static void boilingCostsTemperature(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        int capacity = inventory.getCapacity();

        inventory.fill(new FluidStack(Fluids.WATER, capacity), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(420.0D);
        helper.assertTrue(tank.isBoiling(), "420 K is above the " + celsius(tank.getBoilingPoint()) + " C mark");

        helper.runAfterDelay(HeatTuning.TANK_BOIL_ONSET_TICKS + 60L, () -> {
            double now = tank.getTemperature();
            helper.assertTrue(inventory.getSteamAmount() > 0,
                    "vaporising should have made steam, got " + inventory.getSteamAmount());
            helper.assertTrue(now < 420.0D,
                    "the latent heat has to come out of the contents, the reading is " + celsius(now));
            helper.assertTrue(now > tank.getBoilingPoint(),
                    "and it should not have dropped past the mark yet, got " + celsius(now));
            helper.assertTrue(tank.isBoiling(), "so it should still be going");
        });

        helper.runAfterDelay(FULL_BOIL_TICKS + 100L, () -> {
            helper.assertTrue(inventory.getTotalAmount() == capacity,
                    "nothing is lost either way, holds " + inventory.getTotalAmount() + " of " + capacity);
            helper.assertTrue(tank.getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "and the steam it made has gone into its own pressure, reading "
                            + tank.getPressure() + " kPa");
            helper.assertTrue(inventory.hasLiquid(),
                    "with its mark chasing its temperature a closed vessel stalls rather than going dry, "
                            + "but it has boiled off everything it could, still holds "
                            + inventory.getFluidAmount() + " mB");
            helper.assertTrue(!tank.isBoiling(),
                    "so it has stopped boiling, sitting at " + celsius(tank.getTemperature())
                            + " C against a " + celsius(tank.getBoilingPoint()) + " C mark");
            helper.assertTrue(tank.getTemperature() <= tank.getBoilingPoint() + 1.0E-3D,
                    "the temperature it stalls at is the mark it built, " + celsius(tank.getTemperature())
                            + " C against " + celsius(tank.getBoilingPoint()) + " C");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void boilingFillsTheVesselBeforeItPressurises(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(420.0D);
        int roomToSpend = inventory.getSpace();

        helper.runAfterDelay(HeatTuning.TANK_BOIL_ONSET_TICKS + 2L, () -> {
            helper.assertTrue(inventory.getSteamAmount() > 0,
                    "the boil should have made vapour, holds " + inventory.getSteamAmount() + " mB");
            helper.assertTrue(inventory.getSpace() < roomToSpend,
                    "and it should be standing in the vessel's room, which has closed from "
                            + roomToSpend + " to " + inventory.getSpace() + " mB");
            helper.assertTrue(inventory.getSpace() > 0,
                    "while room is still going spare, " + inventory.getSpace() + " mB of it");
            helper.assertTrue(near(tank.getPressure(), HeatTuning.AMBIENT_PRESSURE),
                    "vapour with somewhere to stand does not push back, reading "
                            + tank.getPressure() + " kPa");
        });

        helper.runAfterDelay(500L, () -> {
            helper.assertTrue(tank.getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "once the room is gone the same boil squeezes instead, reading "
                            + tank.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void aPuddleBoilsAwayWithoutPressurising(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(420.0D);
        helper.assertTrue(tank.isBoiling(), "420 K is well past the mark at ambient");

        helper.runAfterDelay(100L, () -> {
            helper.assertTrue(!inventory.hasLiquid(),
                    "the puddle should have boiled away, still holds " + inventory.getFluidAmount() + " mB");
            helper.assertTrue(inventory.getSteamAmount() > 0,
                    "leaving its vapour behind, " + inventory.getSteamAmount() + " mB of it");
            helper.assertTrue(inventory.getSpace() > 0,
                    "in a vessel that still has room going spare, " + inventory.getSpace() + " mB");
            helper.assertTrue(near(tank.getPressure(), HeatTuning.AMBIENT_PRESSURE),
                    "so nothing was ever squeezed and the pressure is where it started, "
                            + tank.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void condensingGivesBackTheWaterThatExpandedAway(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(420.0D);
        int claimed = 100 * HeatTuning.TANK_STEAM_EXPANSION;

        helper.runAfterDelay(HeatTuning.TANK_BOIL_ONSET_TICKS + 10L, () -> {
            helper.assertTrue(inventory.getFluidAmount() == 0,
                    "the puddle should have boiled away, holds " + inventory.getFluidAmount() + " mB");
            helper.assertTrue(inventory.getSteamAmount() == claimed,
                    "claiming its share of the vessel, holds " + inventory.getSteamAmount()
                            + " mB of " + claimed + " mB");
            helper.assertTrue(inventory.getSpace() > 0,
                    "in a vessel that still has room to spare, " + inventory.getSpace() + " mB");

            tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);
            int moved = inventory.condense(inventory.getSteamAmount());
            helper.assertTrue(moved == claimed,
                    "condensing should take all of the vapour back, moved " + moved + " mB");
            helper.assertTrue(inventory.getFluidAmount() == 100,
                    "and give back exactly the water that boiled, holds " + inventory.getFluidAmount()
                            + " mB of 100 mB");
            helper.assertTrue(inventory.getFluid().is(Fluids.WATER),
                    "as water, got " + inventory.getFluid());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void condensingRelievesBuiltUpPressure(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        inventory.vaporise(4000);
        tank.setPressure(2000.0D);
        tank.setTemperature(400.0D);
        helper.assertTrue(tank.isCondensing(),
                "steam at 400 K under a " + celsius(tank.getBoilingPoint()) + " C mark should be condensing");
        double high = tank.getPressure();

        helper.runAfterDelay(HeatTuning.TANK_CONDENSE_ONSET_TICKS + 100L, () -> {
            helper.assertTrue(inventory.getSteamAmount() < 4000,
                    "vapour should have condensed, still holds " + inventory.getSteamAmount() + " mB");
            helper.assertTrue(tank.getPressure() < high,
                    "and the vessel should have let the pressure back down, reading "
                            + tank.getPressure() + " kPa against " + high + " kPa");
            helper.assertTrue(tank.getPressure() >= HeatTuning.TANK_CONDENSER_VACUUM_PRESSURE - 1.0E-6D,
                    "though condensation should never pass the vacuum floor, reading "
                            + tank.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void steamCarriesItsWaterEquivalentBetweenTanks(GameTestHelper helper) {
        BlockPos source = new BlockPos(0, 2, 1);
        BlockPos sink = new BlockPos(2, 2, 1);
        helper.setBlock(source, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(sink, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity boiler = tankAt(helper, helper.absolutePos(source));
        ReinforcedTankBlockEntity receiver = tankAt(helper, helper.absolutePos(sink));
        helper.assertTrue(boiler != null && receiver != null, "both tanks exist");

        boiler.vesselInventory().fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE);
        boiler.setPressure(HeatTuning.AMBIENT_PRESSURE);
        boiler.setTemperature(420.0D);

        helper.runAfterDelay(HeatTuning.TANK_BOIL_ONSET_TICKS + 20L, () -> {
            int steam = boiler.vesselInventory().getSteamAmount();
            helper.assertTrue(steam > 100,
                    "boiling a puddle should expand it, got " + steam + " mB of steam");
            FluidStack drained = boiler.vesselInventory().drainSteam(steam, FluidAction.EXECUTE);
            helper.assertTrue(drained.getAmount() == 100,
                    "draining expanded steam should hand back its water equivalent, got "
                            + drained.getAmount() + " mB");

            int taken = receiver.vesselInventory().fill(drained, FluidAction.EXECUTE);
            helper.assertTrue(taken == 100, "the receiver should take the water equivalent, took " + taken);
            receiver.vesselInventory().condense(100);

            helper.assertTrue(receiver.vesselInventory().getFluidAmount() == 100,
                    "condensing transported steam should give back exactly the water it was boiled from, got "
                            + receiver.vesselInventory().getFluidAmount() + " mB");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void moreHeatedColumnsBoilMore(GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                helper.setBlock(new BlockPos(x, 0, z), Blocks.MAGMA_BLOCK.defaultBlockState());
            }
        }
        for (int y = 1; y <= 3; y++) {
            for (int x = 0; x < 3; x++) {
                for (int z = 0; z < 3; z++) {
                    helper.setBlock(new BlockPos(x, y, z),
                            SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
                }
            }
        }

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(new BlockPos(0, 1, 0)));
        helper.assertTrue(tank != null, "the tank should have a controller");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        inventory.fill(new FluidStack(Fluids.WATER, 8000), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.TANK_MIN_PRESSURE);
        tank.setTemperature(HeatTuning.TANK_PASSIVE_TEMPERATURE);

        helper.runAfterDelay(100L, () -> {
            helper.assertTrue(tank.getHeaterColumns() == 9,
                    "all nine columns should be heated, reading " + tank.getHeaterColumns());
            helper.assertTrue(inventory.getSteamAmount() > 150000,
                    "nine heated columns should boil far more than one, holds "
                            + inventory.getSteamAmount() + " mB of steam");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void aColdTankCondensesAndPullsAVacuum(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        inventory.vaporise(1000);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);
        helper.assertTrue(tank.isCondensing(), "steam at room temperature should be condensing");

        helper.runAfterDelay(HeatTuning.TANK_CONDENSE_ONSET_TICKS + 120L, () -> {
            helper.assertTrue(inventory.getFluidAmount() > 0,
                    "the vapour should have condensed, holds " + inventory.getFluidAmount() + " mB of water");
            helper.assertTrue(tank.getPressure() < HeatTuning.AMBIENT_PRESSURE,
                    "and the condenser should have pulled a vacuum, reading " + tank.getPressure() + " kPa");
            helper.assertTrue(tank.getPressure() >= HeatTuning.TANK_CONDENSER_VACUUM_PRESSURE - 1.0E-6D,
                    "but never past the vacuum floor, reading " + tank.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void ventedSteamForgetsWhatItWasBoiledFrom(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.LAVA, 1000), FluidAction.EXECUTE);
        inventory.vaporise(1000);
        helper.assertTrue(inventory.getCondensedFrom() == Fluids.LAVA,
                "the vapour should remember it came from lava");
        helper.assertTrue(inventory.getSteamAmount() == 1000, "the lava should have gone over");

        inventory.clearSteam();
        helper.assertTrue(inventory.getCondensedFrom() == null,
                "venting the vapour should forget what it was boiled from");

        inventory.fillSteam(1000, FluidAction.EXECUTE);
        inventory.condense(1000);
        helper.assertTrue(inventory.getFluid().is(Fluids.WATER),
                "steam that arrived from elsewhere should condense as water, got "
                        + BuiltInRegistries.FLUID.getKey(inventory.getFluid().getFluid()));
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void boilingSpeedsUpWithSuperheat(GameTestHelper helper) {
        BlockPos mild = new BlockPos(0, 2, 1);
        BlockPos fierce = new BlockPos(2, 2, 1);
        helper.setBlock(mild, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(fierce, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity mildTank = tankAt(helper, helper.absolutePos(mild));
        ReinforcedTankBlockEntity fierceTank = tankAt(helper, helper.absolutePos(fierce));
        helper.assertTrue(mildTank != null && fierceTank != null, "both tanks exist");

        for (ReinforcedTankBlockEntity tank : new ReinforcedTankBlockEntity[] {mildTank, fierceTank}) {
            tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
            tank.vesselInventory().fill(new FluidStack(Fluids.WATER, tank.vesselInventory().getCapacity()),
                    FluidAction.EXECUTE);
        }

        mildTank.setTemperature(mildTank.getBoilingPoint() + 5.0D);
        fierceTank.setTemperature(fierceTank.getBoilingPoint() + 50.0D);
        helper.assertTrue(mildTank.isBoiling() && fierceTank.isBoiling(), "both tanks are over the mark");
        helper.assertTrue(fierceTank.getTemperature() > mildTank.getTemperature(),
                "the fierce tank should be the hotter of the two");

        helper.runAfterDelay(HeatTuning.TANK_BOIL_ONSET_TICKS + 200L, () -> {
            double mildLeft = mildTank.vesselInventory().getFluidAmount();
            double fierceLeft = fierceTank.vesselInventory().getFluidAmount();
            helper.assertTrue(fierceLeft < mildLeft,
                    "more superheat should boil faster, the fierce tank has " + fierceLeft + " mB left against "
                            + mildLeft);
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void fillLevelDoesNotChangeTemperature(GameTestHelper helper) {
        BlockPos full = new BlockPos(0, 2, 1);
        BlockPos dribble = new BlockPos(2, 2, 1);
        helper.setBlock(full, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(dribble, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity fullTank = tankAt(helper, helper.absolutePos(full));
        ReinforcedTankBlockEntity dribbleTank = tankAt(helper, helper.absolutePos(dribble));
        helper.assertTrue(fullTank != null && dribbleTank != null, "both tanks exist");

        fullTank.getVesselTank().fill(new FluidStack(Fluids.WATER, fullTank.getVesselTank().getCapacity()),
                FluidAction.EXECUTE);
        dribbleTank.getVesselTank().fill(new FluidStack(Fluids.WATER, 1), FluidAction.EXECUTE);
        fullTank.setPressure(HeatTuning.TANK_MAX_PRESSURE);
        dribbleTank.setPressure(HeatTuning.TANK_MAX_PRESSURE);

        helper.runAfterDelay(5L, () -> {
            helper.setBlock(full.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
            helper.setBlock(dribble.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        });

        helper.runAfterDelay(800L, () -> {
            helper.assertTrue(near(fullTank.getTemperature(), HeatTuning.TANK_PASSIVE_TEMPERATURE),
                    "a full tank should hold 50 C, got " + celsius(fullTank.getTemperature()));
            helper.assertTrue(near(dribbleTank.getTemperature(), HeatTuning.TANK_PASSIVE_TEMPERATURE),
                    "a tank holding 1 mB should hold the same 50 C as a full one, got "
                            + celsius(dribbleTank.getTemperature()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void passiveHeaterHoldsFifty(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        tank.getVesselTank().fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.TANK_MAX_PRESSURE);
        tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);

        helper.runAfterDelay(60L, () -> {
            helper.assertTrue(!tank.isHeated(), "nothing under the tank yet");
            helper.assertTrue(tank.getTemperature() == HeatTuning.AMBIENT_TEMPERATURE,
                    "with no heater the temperature should not move, got " + celsius(tank.getTemperature()));
            helper.setBlock(relative.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        });

        helper.runAfterDelay(800L, () -> {
            BlockPos under = helper.absolutePos(relative.below());
            helper.assertTrue(BoilerHeater.findHeat(helper.getLevel(), under,
                            helper.getLevel().getBlockState(under)) == BoilerHeater.PASSIVE_HEAT,
                    "magma should register as a passive boiler heater");
            helper.assertTrue(tank.isHeated(), "the tank should see the magma below it");
            helper.assertTrue(near(tank.getTemperature(), HeatTuning.TANK_PASSIVE_TEMPERATURE),
                    "passive heat should hold 50 C, got " + celsius(tank.getTemperature()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void heatMagnitudeMapsToTemperature(GameTestHelper helper) {
        helper.assertTrue(ReinforcedTankBlockEntity.heaterTargetFor(BoilerHeater.NO_HEAT) == 0.0D,
                "no heat source should not hold the tank at anything");
        helper.assertTrue(ReinforcedTankBlockEntity.heaterTargetFor(BoilerHeater.PASSIVE_HEAT)
                == HeatTuning.TANK_PASSIVE_TEMPERATURE, "passive heat should hold 50 C");
        helper.assertTrue(ReinforcedTankBlockEntity.heaterTargetFor(1) == HeatTuning.TANK_HEATED_TEMPERATURE,
                "a lit burner should hold 120 C");
        helper.assertTrue(ReinforcedTankBlockEntity.heaterTargetFor(2)
                == HeatTuning.TANK_SUPERHEATED_TEMPERATURE, "a seething burner should hold 180 C");
        helper.assertTrue(near(ReinforcedTankBlockEntity.heaterTargetFor(BoilerHeater.PASSIVE_HEAT) - 273.15D,
                50.0D), "passive target should be 50 C");
        helper.assertTrue(near(ReinforcedTankBlockEntity.heaterTargetFor(1) - 273.15D, 120.0D),
                "heated target should be 120 C");
        helper.assertTrue(near(ReinforcedTankBlockEntity.heaterTargetFor(2) - 273.15D, 180.0D),
                "superheated target should be 180 C");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void nonControllerBlockCarriesVesselState(GameTestHelper helper) {
        BlockPos lower = new BlockPos(1, 1, 1);
        helper.setBlock(lower, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(lower.above(), SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity controller = tankAt(helper, helper.absolutePos(lower));
        ReinforcedTankBlockEntity top = tankAt(helper, helper.absolutePos(lower.above()));
        helper.assertTrue(controller != null && top != null, "both tanks exist");
        helper.assertTrue(!top.isController(), "the top tank should not be the controller");

        controller.setPressure(1234.5D);
        controller.setTemperature(456.0D);

        CompoundTag tag = top.saveWithFullMetadata(helper.getLevel().registryAccess());
        helper.assertTrue(tag.contains("Pressure", Tag.TAG_DOUBLE),
                "the top tank's tag should carry a pressure, got " + tag);
        helper.assertTrue(Math.abs(tag.getDouble("Pressure") - 1234.5D) < 1.0E-6D,
                "the top tank's tag should carry the controller's pressure, got "
                        + tag.getDouble("Pressure"));
        helper.assertTrue(Math.abs(tag.getDouble("Temperature") - 456.0D) < 1.0E-6D,
                "the top tank's tag should carry the controller's temperature, got "
                        + tag.getDouble("Temperature"));
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void creativeTabHoldsTheTank(GameTestHelper helper) {
        CreativeModeTab tab = SplittheAtom.MAIN_TAB.get();
        helper.assertTrue(tab.getType() == CreativeModeTab.Type.CATEGORY, "the mod gets its own tab");
        helper.assertTrue(BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab) != null,
                "the tab should be registered");

        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(helper.getLevel().enabledFeatures(),
                true, helper.getLevel().registryAccess()));
        helper.assertTrue(tab.hasAnyItems(), "the tab should not be empty or it stays hidden");
        helper.assertTrue(tab.getIconItem().is(SplittheAtom.REINFORCED_TANK_ITEM.get()),
                "the tab icon should be the reinforced tank");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1500)
    public static void boilingMakesSteamInsteadOfEmptyingTheTank(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(relative.below(), Blocks.MAGMA_BLOCK.defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        int capacity = inventory.getCapacity();

        inventory.fill(new FluidStack(Fluids.WATER, capacity), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.TANK_MIN_PRESSURE);
        tank.setTemperature(HeatTuning.TANK_PASSIVE_TEMPERATURE);
        helper.assertTrue(inventory.hasLiquid(), "the tank starts full of water");
        helper.assertTrue(tank.isBoiling(), "50 C is past the " + celsius(tank.getBoilingPoint())
                + " C mark once the vessel is at the triple point");

        helper.runAfterDelay(FULL_BOIL_TICKS, () -> {
            helper.assertTrue(inventory.hasLiquid(),
                    "a closed vessel stalls with water still in it rather than going dry, holds "
                            + inventory.getFluidAmount() + " mB");
            helper.assertTrue(inventory.getSteamAmount() > 0,
                    "with the steam it did make in the headspace, " + inventory.getSteamAmount() + " mB");
            helper.assertTrue(inventory.getTotalAmount() == capacity,
                    "and nothing lost either way, holds " + inventory.getTotalAmount() + " of " + capacity);
            helper.assertTrue(inventory.getSteam().is(StaFluids.STEAM.get()),
                    "the headspace should hold sta:steam");
            helper.assertTrue(!tank.isBoiling(),
                    "and it should have stopped, sitting at " + celsius(tank.getTemperature())
                            + " C against a " + celsius(tank.getBoilingPoint()) + " C mark");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1200)
    public static void steamKeepsCondensingAsTheVacuumForms(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        inventory.vaporise(4000);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);

        int onset = HeatTuning.TANK_CONDENSE_ONSET_TICKS;
        int[] halfway = new int[1];
        helper.runAfterDelay(onset + 20L, () -> halfway[0] = inventory.getFluidAmount());
        helper.runAfterDelay(onset + 40L, () -> {
            int first = halfway[0];
            int second = inventory.getFluidAmount() - first;
            helper.assertTrue(first > 0, "twenty ticks should have brought some water back, " + first + " mB");
            helper.assertTrue(second > 0,
                    "and it should keep condensing as the vacuum forms, " + second + " mB");
            helper.assertTrue(second <= first,
                    "with the rate easing off as the vacuum deepens, " + first + " mB then " + second + " mB");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 6000)
    public static void steamCondensesBackWhenItCools(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        int capacity = inventory.getCapacity();

        inventory.fill(new FluidStack(Fluids.WATER, CONDENSE_PARCEL), FluidAction.EXECUTE);
        inventory.vaporise(CONDENSE_PARCEL);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);

        helper.assertTrue(inventory.hasSteam() && !inventory.hasLiquid(),
                "the tank starts as pure steam below the boiling point");
        helper.assertTrue(tank.isCondensing(),
                "steam sitting at " + celsius(tank.getTemperature()) + " C under a "
                        + celsius(tank.getBoilingPoint()) + " C boiling point should condense");

        helper.runAfterDelay(FULL_CONDENSE_TICKS, () -> {
            helper.assertTrue(!inventory.hasSteam(),
                    "the steam should all have condensed, " + inventory.getSteamAmount() + " mB left");
            helper.assertTrue(inventory.getFluidAmount() == CONDENSE_PARCEL,
                    "condensing should give back the whole volume of water, got "
                            + inventory.getFluidAmount() + " mB of " + CONDENSE_PARCEL);
            helper.assertTrue(inventory.getFluid().is(Fluids.WATER),
                    "steam made from water should condense back into water, got " + inventory.getFluid());
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void raisingPressureKeepsSteamStable(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        int capacity = inventory.getCapacity();

        tank.setPressure(HeatTuning.TANK_MAX_PRESSURE);
        double hotPoint = tank.getBoilingPoint();
        helper.assertTrue(hotPoint > HeatTuning.AMBIENT_TEMPERATURE,
                "maximum pressure should boil far above ambient, got " + celsius(hotPoint) + " C");

        inventory.fill(new FluidStack(Fluids.WATER, capacity), FluidAction.EXECUTE);
        tank.setTemperature(hotPoint + 20.0D);
        inventory.vaporise(capacity);
        helper.assertTrue(inventory.hasSteam(),
                "water taken past the pressurised boiling point should become steam");
        helper.assertTrue(!tank.isCondensing(),
                "steam sitting above the pressurised boiling point should not condense");

        helper.runAfterDelay(HeatTuning.TANK_CONDENSE_ONSET_TICKS + HeatTuning.BOIL_DURATION_TICKS * 2L, () -> {
            helper.assertTrue(inventory.getSteamAmount() == capacity,
                    "a pressurised tank should hold on to its steam, " + inventory.getSteamAmount() + " mB left");
            helper.assertTrue(!tank.isCondensing(),
                    "the steam should still be stable against the raised boiling point");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void steamSurvivesSaveAndReload(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        inventory.fill(new FluidStack(Fluids.WATER, 2000), FluidAction.EXECUTE);
        inventory.vaporise(1000);
        tank.setPressure(750.0D);

        CompoundTag tag = tank.saveWithFullMetadata(helper.getLevel().registryAccess());
        helper.assertTrue(tag.contains("TankContent"), "the tank writes its contents");

        ReinforcedFluidTank reloaded = new ReinforcedFluidTank(inventory.getCapacity(), stack -> {});
        reloaded.readFromNBT(helper.getLevel().registryAccess(), tag.getCompound("TankContent"));

        helper.assertTrue(reloaded.getFluidAmount() == 1000,
                "the liquid should survive the round trip, got " + reloaded.getFluidAmount());
        helper.assertTrue(reloaded.getSteamAmount() == 1000,
                "the steam should survive the round trip, got " + reloaded.getSteamAmount());
        helper.assertTrue(reloaded.getSteam().is(StaFluids.STEAM.get()), "the steam should still be steam");
        helper.assertTrue(reloaded.getSpace() == inventory.getCapacity() - 2000,
                "the headspace should still be taken up after loading");
        helper.assertTrue(Math.abs(tag.getDouble("Pressure") - 750.0D) < 1.0E-6D,
                "the pressure should survive too, got " + tag.getDouble("Pressure"));
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void steamHasNoWorldForm(GameTestHelper helper) {
        helper.assertTrue(StaFluids.STEAM.get().getBucket() == net.minecraft.world.item.Items.AIR,
                "steam should have no bucket to scoop it up with");
        helper.assertTrue(StaFluids.STEAM.get().defaultFluidState().createLegacyBlock().isAir(),
                "placing steam should resolve to air rather than a liquid block");
        helper.assertTrue(StaFluids.STEAM_TYPE.get().isLighterThanAir(),
                "steam should be treated as a gas so it renders above the liquid");
        helper.assertTrue(!StaFluids.STEAM_TYPE.get().canConvertToSource(null),
                "steam should never make a source block");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void steamCanBePipedBothWays(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        inventory.vaporise(4000);
        helper.assertTrue(inventory.getSteamAmount() == 4000, "half the tank is steam");

        FluidStack request = new FluidStack(StaFluids.STEAM.get(), 1500);
        helper.assertTrue(inventory.drain(request, FluidAction.SIMULATE).getAmount() == 1500,
                "a pipe should be able to see how much steam it could take");

        FluidStack pulled = inventory.drain(request, FluidAction.EXECUTE);
        helper.assertTrue(pulled.getAmount() == 1500, "draining should hand back the requested steam");
        helper.assertTrue(pulled.is(StaFluids.STEAM.get()), "what comes out should be steam");
        helper.assertTrue(inventory.getSteamAmount() == 2500,
                "the headspace should shrink by what was drained, got " + inventory.getSteamAmount());
        helper.assertTrue(inventory.getFluidAmount() == 0, "the liquid should be untouched by draining steam");
        helper.assertTrue(inventory.getSpace() == inventory.getCapacity() - inventory.getSteamAmount(),
                "venting the steam should free the room it occupied, got " + inventory.getSpace());

        FluidStack over = inventory.drain(new FluidStack(StaFluids.STEAM.get(), 9999), FluidAction.EXECUTE);
        helper.assertTrue(over.getAmount() == 2500, "draining should be clamped to what is actually there");
        helper.assertTrue(!inventory.hasSteam(), "the tank should be able to be emptied of steam entirely");
        helper.assertTrue(inventory.getSpace() == inventory.getCapacity(),
                "an emptied tank should accept a full vessel of liquid again");

        int poured = inventory.fill(new FluidStack(StaFluids.STEAM.get(), 900), FluidAction.EXECUTE);
        helper.assertTrue(poured == 900, "steam should be pourable in from a pipe, took " + poured + " mB");
        helper.assertTrue(inventory.getSteamAmount() == 900, "and it should land in the headspace");
        helper.assertTrue(inventory.getFluidAmount() == 0, "without disturbing the liquid");

        int mixed = inventory.fill(new FluidStack(Fluids.WATER, inventory.getCapacity()),
                FluidAction.EXECUTE);
        helper.assertTrue(mixed == inventory.getCapacity() - 900,
                "liquid and steam should share one vessel, took " + mixed + " mB of "
                        + (inventory.getCapacity() - 900));
        helper.assertTrue(inventory.getTotalAmount() == inventory.getCapacity(),
                "so the tank ends up exactly full, holds " + inventory.getTotalAmount());
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void contentsStayInsideTheTank(GameTestHelper helper) {
        int height = 4;
        int capacity = 64000;
        float floor = TankColumn.floor();
        float ceiling = TankColumn.ceiling(height);

        TankColumn both = TankColumn.of(height, 2000, 24000, capacity);
        helper.assertTrue(both.hasLiquid() && both.hasVapour(), "a mixed tank draws both layers");
        helper.assertTrue(both.liquidMin() >= floor,
                "the liquid must not sink below the floor of the vessel, got " + both.liquidMin());
        helper.assertTrue(both.liquidMax() <= ceiling, "the liquid must not rise past the ceiling");
        helper.assertTrue(both.vapourMax() <= ceiling,
                "the steam must not poke out of the top, got " + both.vapourMax());
        helper.assertTrue(both.vapourMin() >= floor, "the steam must not sink below the floor");
        helper.assertTrue(both.liquidMin() >= 0.0F, "nothing may render below the tank block itself");
        helper.assertTrue(both.vapourMin() >= both.liquidMax(),
                "the steam sits above the liquid, got " + both.vapourMin() + " against " + both.liquidMax());

        TankColumn steamOnly = TankColumn.of(height, 0, 24000, capacity);
        helper.assertTrue(!steamOnly.hasLiquid(), "a tank of pure steam has no liquid layer");
        helper.assertTrue(steamOnly.vapourMax() >= ceiling - 1.0E-4F,
                "pure steam should sit flush against the ceiling, got " + steamOnly.vapourMax()
                        + " against " + ceiling);
        helper.assertTrue(steamOnly.vapourMin() > floor,
                "pure steam should not slump to the floor, got " + steamOnly.vapourMin());

        TankColumn liquidOnly = TankColumn.of(height, 64000, 0, capacity);
        helper.assertTrue(!liquidOnly.hasVapour(), "a tank of pure liquid has no steam layer");
        helper.assertTrue(near(liquidOnly.liquidMin(), floor), "liquid starts at the floor");
        helper.assertTrue(near(liquidOnly.liquidMax(), ceiling),
                "a full tank of liquid should reach the ceiling, got " + liquidOnly.liquidMax()
                        + " against " + ceiling);

        TankColumn full = TankColumn.of(height, 40000, 24000, capacity);
        helper.assertTrue(near(full.liquidMax(), full.vapourMin()),
                "in a full tank the two layers should meet exactly, got " + full.liquidMax() + " and "
                        + full.vapourMin());

        helper.assertTrue(TankColumn.of(height, 0, 0, capacity).isEmpty(), "an empty tank draws nothing");
        helper.assertTrue(TankColumn.of(0, 100, 100, capacity).isEmpty(), "a zero height tank draws nothing");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 300)
    public static void aCreatePipeCanPullBothFluids(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(relative.below(), Blocks.AIR.defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
        inventory.vaporise(2000);
        helper.assertTrue(inventory.getFluidAmount() == 2000 && inventory.getSteamAmount() == 2000,
                "the tank should hold half liquid and half steam, got " + inventory.getFluidAmount() + " and "
                        + inventory.getSteamAmount());

        IFluidHandler handler = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(relative), null);
        helper.assertTrue(handler != null, "the tank should expose a fluid handler for pipes");

        ICapabilityProvider<IFluidHandler> provider = ICapabilityProvider.of(handler);
        FlowSource.FluidHandler source =
                new FlowSource.FluidHandler(new BlockFace(helper.absolutePos(relative), Direction.UP)) {
                    public ICapabilityProvider<IFluidHandler> provideHandler() {
                        return provider;
                    }
                };

        helper.assertTrue(inventory.getTanks() == 2,
                "the tank should advertise two fluids to pipes, got " + inventory.getTanks());
        helper.assertTrue(inventory.getFluidInTank(ReinforcedFluidTank.STEAM_TANK).is(StaFluids.STEAM.get()),
                "the second tank should be the steam");

        helper.assertTrue(source.provideFluid(stack -> true).is(Fluids.WATER),
                "a pipe should pull the liquid while there is any left");
        helper.assertTrue(source.provideFluid(stack -> true).is(Fluids.WATER),
                "and keep pulling it while the liquid lasts");

        inventory.drain(new FluidStack(Fluids.WATER, 2000), FluidAction.EXECUTE);
        helper.assertTrue(!inventory.hasLiquid(), "the liquid side is now empty");

        FluidStack pulled = source.provideFluid(stack -> true);
        helper.assertTrue(pulled.is(StaFluids.STEAM.get()),
                "with no liquid left a pipe should find and pull the steam, got " + pulled);
        helper.assertTrue(pulled.getAmount() == 1, "a pipe probes for a single mB first, got " + pulled.getAmount());

        helper.assertTrue(source.provideFluid(stack -> stack.is(StaFluids.STEAM.get())).is(StaFluids.STEAM.get()),
                "a pipe filtering for steam should be able to reach it");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void addingColdWaterCoolsByMixing(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        int capacity = inventory.getCapacity();

        int bucket = 1000;
        inventory.fill(new FluidStack(Fluids.WATER, capacity - bucket), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.TANK_MAX_PRESSURE);
        tank.setTemperature(HeatTuning.TANK_HEATED_TEMPERATURE);
        double hot = tank.getTemperature();
        helper.assertTrue(near(hot, HeatTuning.TANK_HEATED_TEMPERATURE), "the tank starts at 120 C");
        helper.assertTrue(inventory.getSpace() == bucket, "with room for one bucket left");

        tank.fillWithAmbientWater(bucket);

        double beforeCapacity = (capacity - bucket) * HeatTuning.TANK_LIQUID_SPECIFIC_HEAT;
        double addedCapacity = bucket * HeatTuning.TANK_INCOMING_SPECIFIC_HEAT;
        double expected = (hot * beforeCapacity
                + HeatTuning.AMBIENT_TEMPERATURE * addedCapacity) / (beforeCapacity + addedCapacity);

        helper.assertTrue(Math.abs(tank.getTemperature() - expected) < 0.5D,
                "ten hot and one cold should mix to " + celsius(expected) + " C, reading is "
                        + celsius(tank.getTemperature()));
        helper.assertTrue(tank.getTemperature() < hot, "so the reading should have come down");
        helper.assertTrue(tank.getTemperature() > HeatTuning.AMBIENT_TEMPERATURE,
                "but not all the way to ambient, it is " + celsius(tank.getTemperature()));
        helper.assertTrue(inventory.getFluidAmount() == capacity,
                "and all of it should still be in there, holds " + inventory.getFluidAmount());
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 900)
    public static void steamKeepsTheTemperatureOfTheTank(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        int capacity = inventory.getCapacity();

        inventory.fill(new FluidStack(Fluids.WATER, capacity), FluidAction.EXECUTE);
        inventory.vaporise(capacity);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(350.0D);
        helper.assertTrue(inventory.hasSteam() && !inventory.hasLiquid(),
                "the tank holds pure steam at 350 K");
        helper.assertTrue(tank.isCondensing(), "which is under the " + celsius(tank.getBoilingPoint())
                + " C mark, so it should be condensing");

        double before = tank.getTemperature();
        helper.runAfterDelay(HeatTuning.TANK_CONDENSE_ONSET_TICKS + 100L, () -> {
            helper.assertTrue(inventory.getFluidAmount() > 0,
                    "some of it should have condensed, holds " + inventory.getFluidAmount() + " mB");
            helper.assertTrue(Math.abs(tank.getTemperature() - before) < 0.5D,
                    "condensing should not move the reading, " + celsius(before) + " C became "
                            + celsius(tank.getTemperature()));
            helper.succeed();
        });
    }


    @GameTest(template = "empty3x3x4")
    public static void aPipeRunDoesNotCoolTheVessel(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        int capacity = inventory.getCapacity();

        inventory.fill(new FluidStack(Fluids.WATER, capacity / 2), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(400.0D);
        double hot = tank.getTemperature();

        inventory.fill(new FluidStack(StaFluids.STEAM.get(), capacity / 4), FluidAction.EXECUTE);

        helper.assertTrue(Math.abs(tank.getTemperature() - hot) < 0.5D,
                "pipe transfer should leave the reading alone, " + celsius(hot) + " C became "
                        + celsius(tank.getTemperature()));
        helper.assertTrue(inventory.getSteamAmount() == capacity / 4,
                "and the vapour should have landed, holds " + inventory.getSteamAmount());
        helper.succeed();
    }


    @GameTest(template = "empty3x3x4", timeoutTicks = 1500)
    public static void heatedSteamStaysAtTheHeatTemperature(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.setBlock(relative.below(), Blocks.MAGMA_BLOCK.defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();
        int capacity = inventory.getCapacity();

        inventory.fill(new FluidStack(Fluids.WATER, capacity), FluidAction.EXECUTE);
        tank.setPressure(HeatTuning.TANK_MIN_PRESSURE);
        tank.setTemperature(HeatTuning.TANK_PASSIVE_TEMPERATURE);
        helper.assertTrue(tank.isBoiling(), "50 C is past the " + celsius(tank.getBoilingPoint()) + " C mark");

        helper.runAfterDelay(FULL_BOIL_TICKS, () -> {
            helper.assertTrue(inventory.getSteamAmount() > 0,
                    "it should have made vapour, holds " + inventory.getSteamAmount() + " mB");
            helper.assertTrue(tank.getTemperature() > HeatTuning.TANK_PASSIVE_TEMPERATURE - 12.0D,
                    "and the heat should still be in the vapour rather than lost to the wall, the "
                            + "reading is " + celsius(tank.getTemperature()) + " C");
            helper.assertTrue(Math.abs(tank.getTemperature() - tank.getBoilingPoint()) < 1.0D,
                    "and it should be resting against the " + celsius(tank.getBoilingPoint())
                            + " C mark it raised itself to, the reading is "
                            + celsius(tank.getTemperature()) + " C");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 1500)
    public static void anUnheatedVesselKeepsItsVapourHot(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, inventory.getCapacity()), FluidAction.EXECUTE);
        inventory.vaporise(inventory.getCapacity());
        tank.setPressure(HeatTuning.AMBIENT_PRESSURE);
        tank.setTemperature(400.0D);

        helper.runAfterDelay(300L, () -> {
            helper.assertTrue(inventory.getSteamAmount() == inventory.getCapacity(),
                    "an insulated vessel should not condense its own vapour, holds "
                            + inventory.getSteamAmount() + " mB");
            helper.assertTrue(near(tank.getTemperature(), 400.0D),
                    "or cool it either, the reading is " + celsius(tank.getTemperature()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void condensingSteamDoesNotTopUpAnUnrelatedLiquid(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.LAVA, 1000), FluidAction.EXECUTE);
        inventory.vaporise(1000);
        helper.assertTrue(inventory.getSteamAmount() == 1000,
                "the lava should have gone over, holds " + inventory.getSteamAmount() + " mB of steam");
        helper.assertTrue(inventory.getCondensedFrom() == Fluids.LAVA,
                "and the vapour should remember what it came from");

        inventory.setFluid(new FluidStack(Fluids.WATER, 500));

        int condensed = inventory.condense(500);
        helper.assertTrue(condensed == 0,
                "vapour belonging to another liquid should not condense, but it moved " + condensed + " mB");
        helper.assertTrue(inventory.getFluid().is(Fluids.WATER) && inventory.getFluidAmount() == 500,
                "the water should be left exactly as it was, holds " + inventory.getFluidAmount() + " mB of "
                        + BuiltInRegistries.FLUID.getKey(inventory.getFluid().getFluid()));
        helper.assertTrue(inventory.getSteamAmount() == 1000,
                "and the vapour should all still be there, holds " + inventory.getSteamAmount() + " mB");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void condensingNeverOverfillsTheVessel(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 2, 1);
        helper.setBlock(relative, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());

        ReinforcedTankBlockEntity tank = tankAt(helper, helper.absolutePos(relative));
        helper.assertTrue(tank != null, "tank block entity exists");
        ReinforcedFluidTank inventory = tank.vesselInventory();

        inventory.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
        inventory.vaporise(1000);

        inventory.setFluid(new FluidStack(Fluids.WATER, inventory.getCapacity()));
        int spilled = inventory.condense(1000);

        helper.assertTrue(spilled == 0,
                "condensing into a vessel with no room should do nothing, but it moved " + spilled + " mB");
        helper.assertTrue(inventory.getFluidAmount() <= inventory.getCapacity(),
                "and it should never leave the vessel overfull, holds " + inventory.getFluidAmount()
                        + " mB of " + inventory.getCapacity());
        helper.assertTrue(inventory.getSteamAmount() == 1000,
                "so the vapour should still be waiting, holds " + inventory.getSteamAmount() + " mB");
        helper.succeed();
    }

    private static boolean near(double actual, double expected) {
        return Math.abs(actual - expected) < 1.0D;
    }

    private static String celsius(double kelvin) {
        return String.format(java.util.Locale.ROOT, "%.2f", kelvin - WaterPhysics.ZERO_CELSIUS);
    }

    private static ReinforcedTankBlockEntity tankAt(GameTestHelper helper, BlockPos pos) {
        BlockEntity be = helper.getLevel().getBlockEntity(pos);
        return be instanceof ReinforcedTankBlockEntity tank ? tank : null;
    }
}
