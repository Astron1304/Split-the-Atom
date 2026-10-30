package net.multyfora.sta.reactor;

import java.util.Locale;

import net.multyfora.sta.ReactorPlantDemo;
import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.SmallTurbineBlock;
import net.multyfora.sta.turbine.SmallTurbineBlockEntity;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class ReactorPlantTest {

    private static final BlockPos CENTER = new BlockPos(7, 2, 7);
    private static final double ROD_STEAM = ReactorTuning.ROD_POWER / HeatTuning.TANK_LATENT_HEAT;
    private static final double STEAM_GENERATOR_KPA = 7000.0D;

    @GameTest(template = "empty16x32x16", timeoutTicks = 600)
    public static void aPressuriserOnTheHotLegHoldsASealedCoreLiquid(GameTestHelper helper) {
        build(helper, true);
        BlockPos hotLeg = CENTER.offset(0, 1, 3);
        BlockPos pressuriser = hotLeg.above();
        helper.setBlock(hotLeg, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(pressuriser, SplittheAtom.PRESSURISER.get());
        helper.runAfterDelay(5L, () -> controller(helper).getTank()
                .fill(new FluidStack(Fluids.WATER, full()), FluidAction.EXECUTE));

        helper.runAfterDelay(200L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            helper.assertTrue(vat.isSealed(), "a full lid should seal the vat");
            helper.assertTrue(vat.getPressure() > 1000.0D,
                    "a pressuriser on the hot leg should charge the sealed vat, it is at " + vat.getPressure() + " kPa");
            helper.assertTrue(vat.getBoilingPoint() > WaterPhysics.ZERO_CELSIUS + 180.0D,
                    "which keeps its water liquid far past 100 C, it now boils at " + celsius(vat.getBoilingPoint()));

            helper.setBlock(pressuriser, Blocks.AIR);
            helper.runAfterDelay(ReactorTuning.PRESSURE_HOLD_TICKS + 120L, () -> {
                helper.assertTrue(vat.getPressure() < HeatTuning.AMBIENT_PRESSURE + 10.0D,
                        "with nothing topping it up the vat bleeds back down, it is at " + vat.getPressure()
                                + " kPa");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void anOpenVatCannotHoldPressure(GameTestHelper helper) {
        build(helper, false);
        BlockPos hotLeg = CENTER.offset(0, 1, 3);
        helper.setBlock(hotLeg, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(hotLeg.above(), SplittheAtom.PRESSURISER.get());
        helper.runAfterDelay(200L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            helper.assertTrue(vat.isController() && !vat.isSealed(), "without a lid the vat forms but stays open");
            helper.assertTrue(vat.getPressure() <= HeatTuning.AMBIENT_PRESSURE + 1.0E-6D,
                    "and an open top vents whatever the pressuriser gives it, it is at " + vat.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void openingTheLidFlashesTheCore(GameTestHelper helper) {
        build(helper, true);
        helper.onEachTick(() -> {
            if (controller(helper) != null) {
                controller(helper).charge(HeatTuning.PRESSURISER_MAX_PRESSURE);
            }
        });
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.getTank().fill(new FluidStack(Fluids.WATER, full()), FluidAction.EXECUTE);
            vat.setTemperature(550.0D);
        });

        helper.runAfterDelay(60L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            helper.assertTrue(vat.getTank().getFluidAmount() == full(),
                    "sealed and held at pressure, 277 C water stays put, the vat holds "
                            + vat.getTank().getFluidAmount() + " mB");
            helper.setBlock(CENTER.offset(1, 4, 0), Blocks.AIR);
            helper.runAfterDelay(150L, () -> {
                double boiling = WaterPhysics.boilingPointKelvin(HeatTuning.AMBIENT_PRESSURE);
                helper.assertTrue(!vat.isSealed(), "a hole in the lid unseals the vat");
                helper.assertTrue(vat.getTank().getFluidAmount() < full(),
                        "and the water past 100 C flashes to steam");
                helper.assertTrue(vat.getTemperature() <= boiling + 0.5D,
                        "leaving the rest at the open boiling point, it reads " + celsius(vat.getTemperature()));
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 1200)
    public static void eachRodRaisesItsShareOfSteam(GameTestHelper helper) {
        build(helper, true);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(CENTER.offset(0, y, 0), SplittheAtom.FUEL_ROD.get());
        }
        BlockPos hotLeg = CENTER.offset(0, 1, 3);
        BlockPos generator = hotLeg.south();
        helper.setBlock(hotLeg, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(generator, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(generator.above(), SplittheAtom.REINFORCED_TANK.get());

        double kPa = 2000.0D;
        double settled = WaterPhysics.boilingPointKelvin(kPa)
                + 3.0D * ReactorTuning.ROD_POWER / (ReactorTuning.STEAM_GENERATOR_CONDUCTANCE * 2.0D);
        long[] drawn = { 0L };
        long[] counting = { 0L };
        helper.onEachTick(() -> {
            SteelVatBlockEntity vat = controller(helper);
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            if (vat == null || tank == null) {
                return;
            }
            vat.charge(HeatTuning.PRESSURISER_MAX_PRESSURE);
            ReinforcedFluidTank contents = tank.vesselInventory();
            int taken = contents.drainSteam(Integer.MAX_VALUE, FluidAction.EXECUTE).getAmount();
            tank.setPressure(kPa);
            contents.fill(new FluidStack(Fluids.WATER, Math.max(0, 8000 - contents.getFluidAmount())),
                    FluidAction.EXECUTE);
            if (counting[0] > 0) {
                drawn[0] += taken;
                counting[0]++;
            }
        });
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.getTank().fill(new FluidStack(Fluids.WATER, full()), FluidAction.EXECUTE);
            vat.setTemperature(settled);
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            tank.vesselInventory().fill(new FluidStack(Fluids.WATER, 8000), FluidAction.EXECUTE);
            tank.setPressure(kPa);
            tank.setTemperature(WaterPhysics.boilingPointKelvin(kPa));
        });
        helper.runAfterDelay(300L, () -> counting[0] = 1L);

        helper.runAfterDelay(900L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            double rate = drawn[0] / (double) (counting[0] - 1);
            double expected = 3.0D * ROD_STEAM;
            helper.assertTrue(vat.getCore().active(), "the core should be running");
            helper.assertTrue(tankAt(helper, generator).isSteamGenerator(),
                    "the tank on the heat pipe should have been fitted with a tube bundle");
            helper.assertTrue(rate > expected * 0.75D && rate < expected * 1.25D,
                    String.format(Locale.ROOT, "three rods should raise about %.0f mB of steam a tick, made %.1f "
                            + "with the core at %s", expected, rate, celsius(vat.getTemperature())));
            helper.assertTrue(vat.getTank().getFluidAmount() == full(),
                    "and the core's own water never leaves it, it holds " + vat.getTank().getFluidAmount() + " mB");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void aHeatPipeOnTheInputCarriesNothing(GameTestHelper helper) {
        build(helper, false);
        BlockPos pipe = CENTER.offset(-3, 2, 0);
        BlockPos generator = pipe.west();
        helper.setBlock(pipe, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(generator, SplittheAtom.REINFORCED_TANK.get());
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.getTank().fill(new FluidStack(Fluids.WATER, full()), FluidAction.EXECUTE);
            vat.setTemperature(360.0D);
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            tank.vesselInventory().fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
            tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);
        });
        helper.runAfterDelay(200L, () -> {
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            helper.assertTrue(tank.getTemperature() < HeatTuning.AMBIENT_TEMPERATURE + 0.5D,
                    "heat pipes only run off the output port, so the tank should still be cold, it reads "
                            + celsius(tank.getTemperature()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 5000)
    public static void theBuiltPlantMakesATonOfStress(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 7));
        ReactorPlantDemo.buildAt(helper.getLevel(), origin);
        helper.runAfterDelay(4500L, () -> {
            String report = ReactorPlantDemo.describe(helper.getLevel(), origin);
            double total = ReactorPlantDemo.totalStress(helper.getLevel(), origin);
            for (SmallTurbineBlockEntity turbine : ReactorPlantDemo.turbines(helper.getLevel(), origin)) {
                helper.assertTrue(!turbine.isTripped() && turbine.getGeneratedSpeed() != 0.0F,
                        "every turbine should be running: " + report);
            }
            helper.assertTrue(total > 8.0E5D, "the plant should be making close to a million SU: " + report);
            helper.assertTrue(ReactorPlantDemo.generator(helper.getLevel(), origin).vesselInventory().getFluidAmount()
                    > ReactorPlantDemo.GENERATOR_WATER / 2, "and the feedwater loop should be keeping the generator "
                            + "topped up: " + report);
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 400)
    public static void aRodsSteamTurnsATurbineHard(GameTestHelper helper) {
        turbineOutput(helper, STEAM_GENERATOR_KPA, (int) Math.round(ROD_STEAM));
        helper.runAfterDelay(240L, () -> {
            double total = suOf(helper);
            helper.assertTrue(total > 50000.0D && total < 90000.0D,
                    "one rod's " + Math.round(ROD_STEAM) + " mB/t of reactor steam should make roughly 65k SU, made "
                            + Math.round(total));
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void aSeethingBurnerIsWorthAPairOfSteamEngines(GameTestHelper helper) {
        BlockPos burnerPos = new BlockPos(1, 1, 1);
        BlockPos boilerPos = new BlockPos(1, 2, 1);
        helper.setBlock(burnerPos, AllBlocks.BLAZE_BURNER.get().defaultBlockState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.SEETHING));
        if (helper.getBlockEntity(burnerPos) instanceof BlazeBurnerBlockEntity burner) {
            burner.isCreative = true;
        }
        helper.setBlock(boilerPos, SplittheAtom.REINFORCED_TANK.get());
        ReinforcedTankBlockEntity boiler = tankAt(helper, boilerPos);
        boiler.vesselInventory().fill(new FluidStack(Fluids.WATER, 6000), FluidAction.EXECUTE);
        boiler.setTemperature(HeatTuning.TANK_SUPERHEATED_TEMPERATURE);

        long[] drawn = { 0L };
        helper.onEachTick(() -> {
            ReinforcedFluidTank contents = boiler.vesselInventory();
            drawn[0] += contents.drainSteam(Integer.MAX_VALUE, FluidAction.EXECUTE).getAmount();
            boiler.setPressure(600.0D);
            contents.fill(new FluidStack(Fluids.WATER, Math.max(0, 6000 - contents.getFluidAmount())),
                    FluidAction.EXECUTE);
        });
        helper.runAfterDelay(100L, () -> drawn[0] = 0L);
        helper.runAfterDelay(500L, () -> {
            double rate = drawn[0] / 400.0D;
            double perEngineMb = rate / 2.0D;
            helper.assertTrue(rate > 25.0D && rate < 50.0D,
                    "a seething column should boil a few dozen mB a tick, it made " + rate);
            helper.assertTrue(ROD_STEAM > 1.5D * rate,
                    "and a reference rod should be worth well over one of them, " + Math.round(ROD_STEAM)
                            + " against " + Math.round(rate) + " mB/t, " + Math.round(perEngineMb) + " per engine");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 400)
    public static void aBurnersSteamMatchesCreatesEngines(GameTestHelper helper) {
        turbineOutput(helper, 600.0D, 36);
        helper.runAfterDelay(240L, () -> {
            double total = suOf(helper);
            helper.assertTrue(total > 24000.0D && total < 48000.0D,
                    "a seething burner's steam should make about the 32k SU two Create engines would, made "
                            + Math.round(total));
            helper.succeed();
        });
    }

    private static void turbineOutput(GameTestHelper helper, double kPa, int mbPerTick) {
        BlockPos sourcePos = new BlockPos(1, 1, 1);
        BlockPos turbinePos = new BlockPos(1, 2, 1);
        BlockPos condenserPos = new BlockPos(2, 2, 1);
        helper.setBlock(sourcePos, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(turbinePos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.STAGES, SmallTurbineBlock.MAX_STAGES));
        helper.setBlock(condenserPos, SplittheAtom.REINFORCED_TANK.get());

        ReinforcedTankBlockEntity source = tankAt(helper, sourcePos);
        ReinforcedTankBlockEntity condenser = tankAt(helper, condenserPos);
        source.vesselInventory().fill(new FluidStack(Fluids.WATER, 2000), FluidAction.EXECUTE);
        condenser.vesselInventory().fill(new FluidStack(Fluids.WATER, 2000), FluidAction.EXECUTE);
        IFluidHandler shaft = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(turbinePos), Direction.UP);
        helper.assertTrue(shaft != null, "the turbine should take steam down its shaft");
        double saturation = WaterPhysics.boilingPointKelvin(kPa);
        helper.onEachTick(() -> {
            source.setPressure(kPa);
            source.setTemperature(saturation);
            condenser.setPressure(HeatTuning.TANK_CONDENSER_VACUUM_PRESSURE);
            condenser.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);
            ReinforcedFluidTank condensate = condenser.vesselInventory();
            condensate.drain(Math.max(0, condensate.getFluidAmount() - 2000), FluidAction.EXECUTE);
            shaft.fill(new FluidStack(StaFluids.STEAM.get(), mbPerTick), FluidAction.EXECUTE);
        });
    }

    private static double suOf(GameTestHelper helper) {
        SmallTurbineBlockEntity turbine = helper.getBlockEntity(new BlockPos(1, 2, 1))
                instanceof SmallTurbineBlockEntity t ? t : null;
        helper.assertTrue(turbine != null && !turbine.isTripped(), "the turbine should be running, inlet "
                + (turbine == null ? "-" : Math.round(turbine.getInletPressure()) + " kPa, exhaust "
                        + Math.round(turbine.getExhaustPressure()) + " kPa"));
        return turbine.calculateAddedStressCapacity() * Math.abs(turbine.getGeneratedSpeed());
    }

    private static ReinforcedTankBlockEntity tankAt(GameTestHelper helper, BlockPos relative) {
        return helper.getBlockEntity(relative) instanceof ReinforcedTankBlockEntity tank ? tank.vessel() : null;
    }

    private static SteelVatBlockEntity controller(GameTestHelper helper) {
        return helper.getBlockEntity(CENTER) instanceof SteelVatBlockEntity vat ? vat : null;
    }

    private static int full() {
        return 15 * FluidTankBlockEntity.getCapacityMultiplier();
    }

    private static String celsius(double kelvin) {
        return String.format(Locale.ROOT, "%.2f C", kelvin - WaterPhysics.ZERO_CELSIUS);
    }

    private static void build(GameTestHelper helper, boolean lid) {
        int radius = 1;
        for (int y = 0; y < 5; y++) {
            for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    if (y == 4) {
                        if (lid && SteelVatStructure.inFootprint(dx, dz, radius)) {
                            helper.setBlock(CENTER.offset(dx, y, dz), SplittheAtom.REACTOR_GLASS_CASING.get());
                        }
                        continue;
                    }
                    boolean part = y == 0 ? SteelVatStructure.inFootprint(dx, dz, radius)
                            : SteelVatStructure.isWall(dx, dz, radius);
                    if (part) {
                        helper.setBlock(CENTER.offset(dx, y, dz), SplittheAtom.STEEL_VAT.get());
                    }
                }
            }
        }
    }
}
