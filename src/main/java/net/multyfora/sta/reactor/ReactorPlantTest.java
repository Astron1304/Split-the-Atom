package net.multyfora.sta.reactor;

import java.util.Locale;

import net.multyfora.sta.ReactorPlantDemo;
import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.pressuriser.PressuriserTest;
import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.TurbineCommands;
import net.multyfora.sta.turbine.TurbineGeneratorBlockEntity;
import net.multyfora.sta.turbine.TurbineLayout;
import net.multyfora.sta.turbine.TurbineSize;
import net.multyfora.sta.turbine.TurbineSteamChestBlockEntity;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
        PressuriserTest.place(helper, pressuriser, Direction.EAST, 64);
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
        PressuriserTest.place(helper, hotLeg.above(), Direction.EAST, 64);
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
                controller(helper).charge(HeatTuning.TANK_MAX_PRESSURE);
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
        helper.setBlock(CENTER.offset(1, 3, 0), SplittheAtom.CONTROL_ROD.get());
        double rods = 3.0D - ReactorTuning.CONTROL_ABSORPTION_SIDE;
        BlockPos hotLeg = CENTER.offset(0, 1, 3);
        BlockPos generator = hotLeg.south();
        helper.setBlock(hotLeg, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(generator, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(generator.above(), SplittheAtom.REINFORCED_TANK.get());
        coldLeg(helper, CENTER);

        double kPa = 2000.0D;
        double settled = WaterPhysics.boilingPointKelvin(kPa)
                + rods * ReactorTuning.ROD_POWER / (ReactorTuning.STEAM_GENERATOR_CONDUCTANCE * 2.0D);
        long[] drawn = { 0L };
        long[] counting = { 0L };
        helper.onEachTick(() -> {
            SteelVatBlockEntity vat = controller(helper);
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            if (vat == null || tank == null) {
                return;
            }
            vat.charge(HeatTuning.TANK_MAX_PRESSURE);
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
            double expected = rods * ROD_STEAM;
            helper.assertTrue(vat.getCore().active(), "the core should be running");
            helper.assertTrue(tankAt(helper, generator).isSteamGenerator(),
                    "the tank on the heat pipe should have been fitted with a tube bundle");
            helper.assertTrue(rate > expected * 0.75D && rate < expected * 1.25D,
                    String.format(Locale.ROOT, "three rods, one damped, should raise about %.0f mB of steam a tick, made %.1f "
                            + "with the core at %s", expected, rate, celsius(vat.getTemperature())));
            helper.assertTrue(vat.getTank().getFluidAmount() + vat.getLoopWater() == full(),
                    "and the core's water only ever leaves it to fill its loop, it holds "
                            + vat.getTank().getFluidAmount() + " mB with " + vat.getLoopWater() + " mB out in the pipes");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void aHotLegWithNoWayBackCarriesNothing(GameTestHelper helper) {
        build(helper, false);
        BlockPos hotLeg = CENTER.offset(0, 1, 3);
        BlockPos generator = hotLeg.south();
        helper.setBlock(hotLeg, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(generator, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(generator.above(), SplittheAtom.REINFORCED_TANK.get());
        warmCoreColdGenerator(helper, generator);
        helper.runAfterDelay(200L, () -> {
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            helper.assertTrue(tank.getTemperature() < HeatTuning.AMBIENT_TEMPERATURE + 0.5D,
                    "with no cold leg the reactor water has nowhere to go, so the generator stays cold, it reads "
                            + celsius(tank.getTemperature()));
            helper.assertTrue(tank.getPrimaryLoop() == HeatPipeNetwork.LoopStatus.NO_RETURN,
                    "and says it has no return line, it reads " + tank.getPrimaryLoop());
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void theLoopIsFilledFromTheCore(GameTestHelper helper) {
        build(helper, false);
        BlockPos hotLeg = CENTER.offset(0, 1, 3);
        BlockPos generator = hotLeg.south();
        helper.setBlock(hotLeg, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(generator, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(generator.above(), SplittheAtom.REINFORCED_TANK.get());
        coldLeg(helper, CENTER);
        warmCoreColdGenerator(helper, generator);
        helper.runAfterDelay(120L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            int volume = 8 * ReactorTuning.PIPE_HOLDS + 2 * ReactorTuning.BUNDLE_HOLDS;
            helper.assertTrue(vat.getLoopVolume() == volume,
                    "a hot leg, a seven pipe cold leg and two blocks of tubes should hold " + volume + " mB, the vat"
                            + " counts " + vat.getLoopVolume());
            helper.assertTrue(vat.getLoopWater() == volume && vat.getTank().getFluidAmount() == full() - volume,
                    "and the vat should have filled it from its own water, leaving " + vat.getTank().getFluidAmount()
                            + " mB with " + vat.getLoopWater() + " out");
            helper.assertTrue(tank.getPrimaryLoop() == HeatPipeNetwork.LoopStatus.FLOWING,
                    "with the loop full the generator has hot water through its tubes, it reads "
                            + tank.getPrimaryLoop());
            helper.assertTrue(tank.getTemperature() > HeatTuning.AMBIENT_TEMPERATURE + 5.0D,
                    "and is being warmed, it reads " + celsius(tank.getTemperature()));
            helper.assertTrue(vat.getLoopFlow() > 0.0D && vat.getColdLegTemperature() < vat.getTemperature() - 0.5D,
                    "the pumped water should come back up the cold leg cooler than it left, out at "
                            + celsius(vat.getTemperature()) + ", back at " + celsius(vat.getColdLegTemperature())
                            + ", " + vat.getLoopFlow() + " mB/t");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void withoutAPumpTheReactorWaterStandsStill(GameTestHelper helper) {
        build(helper, false);
        BlockPos hotLeg = CENTER.offset(0, 1, 3);
        BlockPos generator = hotLeg.south();
        helper.setBlock(hotLeg, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(generator, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(generator.above(), SplittheAtom.REINFORCED_TANK.get());
        coldLeg(helper, CENTER, null);
        warmCoreColdGenerator(helper, generator);
        helper.runAfterDelay(200L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            helper.assertTrue(tank.getPrimaryLoop() == HeatPipeNetwork.LoopStatus.NO_PUMP,
                    "a complete loop with no pump in it should say so, it reads " + tank.getPrimaryLoop());
            helper.assertTrue(vat.getLoopWater() == 0, "nothing draws the reactor's water into the pipes, "
                    + vat.getLoopWater() + " mB out");
            helper.assertTrue(tank.getTemperature() < HeatTuning.AMBIENT_TEMPERATURE + 0.5D,
                    "so no heat reaches the generator, it reads " + celsius(tank.getTemperature()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void aPumpRunningBackwardsStallsTheLoop(GameTestHelper helper) {
        build(helper, false);
        BlockPos hotLeg = CENTER.offset(0, 1, 3);
        BlockPos generator = hotLeg.south();
        helper.setBlock(hotLeg, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(generator, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(generator.above(), SplittheAtom.REINFORCED_TANK.get());
        coldLeg(helper, CENTER, Direction.SOUTH);
        warmCoreColdGenerator(helper, generator);
        helper.runAfterDelay(200L, () -> {
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            helper.assertTrue(tank.getPrimaryLoop() == HeatPipeNetwork.LoopStatus.PUMP_REVERSED,
                    "a cold leg pump pushing away from the reactor fights the loop, it reads " + tank.getPrimaryLoop());
            helper.assertTrue(tank.getTemperature() < HeatTuning.AMBIENT_TEMPERATURE + 0.5D,
                    "and nothing goes round, the generator reads " + celsius(tank.getTemperature()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void joiningTheLegsBypassesTheTubes(GameTestHelper helper) {
        build(helper, false);
        BlockPos hotLeg = CENTER.offset(0, 1, 3);
        BlockPos generator = hotLeg.south();
        helper.setBlock(hotLeg, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(hotLeg.above(), SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(generator, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(generator.above(), SplittheAtom.REINFORCED_TANK.get());
        coldLeg(helper, CENTER);
        warmCoreColdGenerator(helper, generator);
        helper.runAfterDelay(200L, () -> {
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            helper.assertTrue(tank.getPrimaryLoop() == HeatPipeNetwork.LoopStatus.BYPASSED,
                    "a run joining the output and input nozzles shorts the loop, the generator reads "
                            + tank.getPrimaryLoop());
            helper.assertTrue(tank.getTemperature() < HeatTuning.AMBIENT_TEMPERATURE + 0.5D,
                    "so no hot water reaches its tubes, it reads " + celsius(tank.getTemperature()));
            helper.succeed();
        });
    }

    static void coldLeg(GameTestHelper helper, BlockPos center) {
        coldLeg(helper, center, Direction.NORTH);
    }

    static void coldLeg(GameTestHelper helper, BlockPos center, Direction pumping) {
        for (BlockPos pipe : new BlockPos[] { center.offset(3, 2, 0), center.offset(3, 2, 1), center.offset(3, 2, 2),
                center.offset(3, 2, 3), center.offset(3, 2, 4), center.offset(2, 2, 4), center.offset(1, 2, 4) }) {
            helper.setBlock(pipe, SplittheAtom.REACTOR_HEAT_PIPE.get());
        }
        if (pumping == null) {
            return;
        }
        BlockPos pump = center.offset(3, 2, 2);
        helper.setBlock(pump, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, pumping));
        helper.setBlock(pump.east(), AllBlocks.COGWHEEL.getDefaultState()
                .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Z));
        helper.setBlock(pump.east().south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.NORTH));
        if (helper.getBlockEntity(pump.east().south()) instanceof CreativeMotorBlockEntity motor) {
            motor.generatedSpeed.setValue(256);
        }
    }

    private static void warmCoreColdGenerator(GameTestHelper helper, BlockPos generator) {
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.getTank().fill(new FluidStack(Fluids.WATER, full()), FluidAction.EXECUTE);
            vat.setTemperature(360.0D);
            ReinforcedTankBlockEntity tank = tankAt(helper, generator);
            tank.vesselInventory().fill(new FluidStack(Fluids.WATER, 4000), FluidAction.EXECUTE);
            tank.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);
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

    @GameTest(template = "empty32x20x20", timeoutTicks = 5000)
    public static void theBuiltPlantMakesATonOfStress(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(5, 2, 7));
        ReactorPlantDemo.buildAt(helper.getLevel(), origin);
        helper.runAfterDelay(4500L, () -> {
            String report = ReactorPlantDemo.describe(helper.getLevel(), origin);
            TurbineSteamChestBlockEntity inlet = ReactorPlantDemo.turbine(helper.getLevel(), origin);
            TurbineGeneratorBlockEntity hood = ReactorPlantDemo.generatorEnd(helper.getLevel(), origin);
            helper.assertTrue(inlet != null && inlet.isAssembled() && hood != null && hood.getSpeed() != 0.0F,
                    "the turbine should be running: " + report);
            helper.assertTrue(ReactorPlantDemo.totalStress(helper.getLevel(), origin) > 3.0E5D,
                    "the plant should be making a ton of stress: " + report);
            SteelVatBlockEntity vat = (SteelVatBlockEntity) helper.getLevel().getBlockEntity(origin);
            helper.assertTrue(vat.getLoopFlow() > 0.0D && vat.getColdLegTemperature() < vat.getTemperature() - 5.0D,
                    "the coolant pump should drive the reactor water round, back cooler than it left: " + report);
            helper.assertTrue(inlet.steam().hoodPressure() < 15.0D,
                    "the condenser should hold the turbine's exhaust at a vacuum: " + report);
            helper.assertTrue(vat.isSealed() && ControlRodGuideBlock.holdsRod(helper.getLevel().getBlockState(
                    origin.above(ReactorPlantDemo.VAT_LID))), "the lid should be sealed round a control rod "
                            + "guide with a rod through it: " + report);
            helper.assertTrue(helper.getLevel().getBlockState(origin.above(ReactorPlantDemo.VAT_LID - 1)).getBlock()
                    instanceof ControlRodBlock && !vat.isSupercritical() && vat.getCoreDamage() == 0.0D,
                    "its tip dipped into the top of the core so the core never runs away: " + report);
            helper.assertTrue(helper.getLevel().getBlockState(origin.above(ReactorPlantDemo.VAT_LID + 1)).getBlock()
                    instanceof ControlRodBlock && helper.getLevel().getBlockState(origin.above(
                            2 * ReactorPlantDemo.VAT_LID + 1)).is(AllBlocks.STICKY_MECHANICAL_PISTON.get()),
                    "with the control rods parked above it under their piston: " + report);
            helper.assertTrue(ReactorPlantDemo.condenser(helper.getLevel(), origin).getCoolantFlow() > 10.0D,
                    "with cooling water pumped through its waterboxes: " + report);
            helper.assertTrue(ReactorPlantDemo.towerEvaporation(helper.getLevel(), origin) > 0.1D,
                    "the cooling tower should be carrying the heat off as vapour: " + report);
            helper.assertTrue(ReactorPlantDemo.generator(helper.getLevel(), origin).vesselInventory().getFluidAmount()
                    > ReactorPlantDemo.GENERATOR_WATER / 2, "and the feed pump should be keeping the generator "
                            + "topped up from the hotwell: " + report);
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 600)
    public static void aRodsSteamTurnsATurbineHard(GameTestHelper helper) {
        long[] admitted = turbineOn(helper, TurbineSize.STANDARD, STEAM_GENERATOR_KPA);
        helper.runAfterDelay(400L, () -> admitted[0] = 0L);
        helper.runAfterDelay(500L, () -> {
            double flow = admitted[0] / 100.0D;
            double perMb = suPerMb(helper, TurbineSize.STANDARD, flow);
            double rod = perMb * ROD_STEAM;
            helper.assertTrue(rod > 130000.0D && rod < 280000.0D,
                    "one rod's " + Math.round(ROD_STEAM) + " mB/t of reactor steam through a turbine into a condenser "
                            + "should make well over 130k SU, it would make " + Math.round(rod) + " (" + Math.round(perMb)
                            + " SU per mB/t on " + Math.round(flow) + " mB/t)");
            helper.succeed();
        });
    }

    private static final double CREATE_SU_PER_HEAT = 16384.0D;
    private static final double BURNER_BONUS = 1.2D;
    private static final double SEETHING_BOILER_KPA = 210.0D;
    private static final double LIT_BOILER_KPA = 125.0D;

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void aSeethingBurnerBoilsWhatItsTurbineTakes(GameTestHelper helper) {
        long[] drawn = firedBoiler(helper, HeatLevel.SEETHING, HeatTuning.TANK_SUPERHEATED_TEMPERATURE,
                SEETHING_BOILER_KPA);
        helper.runAfterDelay(500L, () -> {
            double rate = drawn[0] / 400.0D;
            helper.assertTrue(rate > 18.0D && rate < 24.0D,
                    "a seething column should boil about the 21 mB/t a low pressure turbine takes at "
                            + Math.round(SEETHING_BOILER_KPA) + " kPa, it made " + rate);
            helper.assertTrue(ROD_STEAM > 2.5D * rate,
                    "and a reference rod should be worth several of them, " + Math.round(ROD_STEAM)
                            + " against " + Math.round(rate) + " mB/t");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 600)
    public static void aLitBurnerBoilsWhatItsTurbineTakes(GameTestHelper helper) {
        long[] drawn = firedBoiler(helper, HeatLevel.KINDLED, HeatTuning.TANK_HEATED_TEMPERATURE, LIT_BOILER_KPA);
        helper.runAfterDelay(500L, () -> {
            double rate = drawn[0] / 400.0D;
            helper.assertTrue(rate > 10.0D && rate < 15.0D,
                    "a lit column should boil about the 12.5 mB/t a low pressure turbine takes at "
                            + Math.round(LIT_BOILER_KPA) + " kPa, it made " + rate);
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 600)
    public static void aSeethingBurnerBeatsTwoCreateEnginesByAFifth(GameTestHelper helper) {
        burnerTurbine(helper, SEETHING_BOILER_KPA, 2, "seething");
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 600)
    public static void aLitBurnerBeatsOneCreateEngineByAFifth(GameTestHelper helper) {
        burnerTurbine(helper, LIT_BOILER_KPA, 1, "lit");
    }

    private static long[] firedBoiler(GameTestHelper helper, HeatLevel heat, double kelvin, double kPa) {
        BlockPos burnerPos = new BlockPos(1, 1, 1);
        BlockPos boilerPos = new BlockPos(1, 2, 1);
        helper.setBlock(burnerPos, AllBlocks.BLAZE_BURNER.get().defaultBlockState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, heat));
        if (helper.getBlockEntity(burnerPos) instanceof BlazeBurnerBlockEntity burner) {
            burner.isCreative = true;
        }
        helper.setBlock(boilerPos, SplittheAtom.REINFORCED_TANK.get());
        ReinforcedTankBlockEntity boiler = tankAt(helper, boilerPos);
        boiler.vesselInventory().fill(new FluidStack(Fluids.WATER, 6000), FluidAction.EXECUTE);
        boiler.setTemperature(kelvin);

        long[] drawn = { 0L };
        helper.onEachTick(() -> {
            ReinforcedFluidTank contents = boiler.vesselInventory();
            drawn[0] += contents.drainSteam(Integer.MAX_VALUE, FluidAction.EXECUTE).getAmount();
            boiler.setPressure(kPa);
            contents.fill(new FluidStack(Fluids.WATER, Math.max(0, 6000 - contents.getFluidAmount())),
                    FluidAction.EXECUTE);
        });
        helper.runAfterDelay(100L, () -> drawn[0] = 0L);
        return drawn;
    }

    private static void burnerTurbine(GameTestHelper helper, double kPa, int createHeat, String burner) {
        long[] admitted = turbineOn(helper, TurbineSize.LOW_PRESSURE, kPa);
        helper.runAfterDelay(400L, () -> admitted[0] = 0L);
        helper.runAfterDelay(500L, () -> {
            double flow = admitted[0] / 100.0D;
            double su = suPerMb(helper, TurbineSize.LOW_PRESSURE, flow) * flow;
            double create = CREATE_SU_PER_HEAT * createHeat;
            double target = create * BURNER_BONUS;
            helper.assertTrue(su > target * 0.92D && su < target * 1.08D,
                    "a " + burner + " burner's boiler through a low pressure turbine at " + Math.round(kPa)
                            + " kPa should make about 20% more than the " + Math.round(create)
                            + " SU Create's engines would, it made " + Math.round(su) + " on " + flow + " mB/t");
            helper.succeed();
        });
    }

    private static final BlockPos TURBINE_CHEST = new BlockPos(2, 10, 8);

    private static long[] turbineOn(GameTestHelper helper, TurbineSize size, double kPa) {
        TurbineSteamChestBlockEntity chest = TurbineCommands.place(helper.getLevel(), helper.absolutePos(TURBINE_CHEST),
                Direction.EAST, size);
        helper.assertTrue(chest != null && chest.isAssembled(), "the turbine should assemble");
        TurbineLayout layout = chest.layout();
        BlockPos supplyPos = layout.inletPort().above();
        BlockPos condenserPos = layout.exhaustPort().below();
        helper.getLevel().setBlockAndUpdate(supplyPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        helper.getLevel().setBlockAndUpdate(condenserPos, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        ReinforcedTankBlockEntity supply = ((ReinforcedTankBlockEntity) helper.getLevel().getBlockEntity(supplyPos)).vessel();
        ReinforcedTankBlockEntity condenser = ((ReinforcedTankBlockEntity) helper.getLevel().getBlockEntity(condenserPos))
                .vessel();
        double saturation = WaterPhysics.boilingPointKelvin(kPa);
        long[] admitted = { 0L };
        helper.onEachTick(() -> {
            ReinforcedFluidTank steam = supply.vesselInventory();
            steam.fill(new FluidStack(StaFluids.STEAM.get(), Math.max(0, 4000 - steam.getSteamAmount())),
                    FluidAction.EXECUTE);
            supply.setPressure(kPa);
            supply.setTemperature(saturation);
            ReinforcedFluidTank spent = condenser.vesselInventory();
            spent.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
            spent.drainSteam(Integer.MAX_VALUE, FluidAction.EXECUTE);
            condenser.setPressure(HeatTuning.TANK_CONDENSER_VACUUM_PRESSURE);
            condenser.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);
            admitted[0] += chest.steam().admitted();
        });
        return admitted;
    }

    private static double suPerMb(GameTestHelper helper, TurbineSize size, double flow) {
        TurbineGeneratorBlockEntity hood = helper.getBlockEntity(TURBINE_CHEST.east(size.length() - 1))
                instanceof TurbineGeneratorBlockEntity h ? h : null;
        helper.assertTrue(hood != null && hood.getSpeed() != 0.0F && flow > 0.0D, "the turbine should be turning, "
                + (hood == null ? "no exhaust hood" : hood.getSpeed() + " RPM") + " on " + flow + " mB/t");
        double su = hood.calculateAddedStressCapacity() * Math.abs(hood.getSpeed());
        return su / flow;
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
