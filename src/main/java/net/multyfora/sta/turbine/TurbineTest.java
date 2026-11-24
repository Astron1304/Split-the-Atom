package net.multyfora.sta.turbine;

import java.util.List;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class TurbineTest {

    private static final BlockPos CHEST = new BlockPos(3, 12, 8);
    private static final double SUPPLY_KPA = 7000.0D;

    private static TurbineSteamChestBlockEntity build(GameTestHelper helper, BlockPos chest, Direction flow,
            TurbineSize size) {
        TurbineSteamChestBlockEntity built = TurbineCommands.place(helper.getLevel(), helper.absolutePos(chest), flow, size);
        helper.assertTrue(built != null && built.isAssembled(), size + " turbine should encase, but: "
                + TurbineStructure.survey(helper.getLevel(), helper.absolutePos(chest).relative(flow)).problem());
        return built;
    }

    private static TurbineGeneratorBlockEntity hood(GameTestHelper helper, TurbineSteamChestBlockEntity chest) {
        return helper.getLevel().getBlockEntity(chest.layout().hood()) instanceof TurbineGeneratorBlockEntity hood
                ? hood : null;
    }

    private static ReinforcedTankBlockEntity tank(GameTestHelper helper, BlockPos absolute) {
        helper.getLevel().setBlockAndUpdate(absolute, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        return helper.getLevel().getBlockEntity(absolute) instanceof ReinforcedTankBlockEntity tank ? tank.vessel() : null;
    }

    private static int holdSupply(ReinforcedTankBlockEntity supply, double kPa) {
        ReinforcedFluidTank steam = supply.vesselInventory();
        int topUp = steam.fill(new FluidStack(StaFluids.STEAM.get(), Math.max(0, 4000 - steam.getSteamAmount())),
                FluidAction.EXECUTE);
        supply.setPressure(kPa);
        supply.setTemperature(WaterPhysics.boilingPointKelvin(kPa));
        return topUp;
    }

    private static int holdCondenser(ReinforcedTankBlockEntity condenser) {
        ReinforcedFluidTank contents = condenser.vesselInventory();
        int taken = contents.drain(Integer.MAX_VALUE, FluidAction.EXECUTE).getAmount();
        taken += contents.drainSteam(Integer.MAX_VALUE, FluidAction.EXECUTE).getAmount();
        condenser.setPressure(HeatTuning.TANK_CONDENSER_VACUUM_PRESSURE);
        condenser.setTemperature(WaterPhysics.boilingPointKelvin(HeatTuning.TANK_CONDENSER_VACUUM_PRESSURE));
        return taken;
    }

    @GameTest(template = "empty16x32x16")
    public static void aLooseBladeOnAPipeNeverClaimsAnEmptyGoggleTooltip(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(4, 2, 4);
        helper.setBlock(pipe, AllBlocks.FLUID_PIPE.getDefaultState());
        helper.setBlock(pipe.above(), SplittheAtom.TURBINE_HP_STAGE.get());
        helper.setBlock(pipe.above(2), SplittheAtom.TURBINE_LP_STAGE.get());
        helper.runAfterDelay(5L, () -> {
            for (BlockPos blade : List.of(pipe.above(), pipe.above(2))) {
                if (!(helper.getBlockEntity(blade) instanceof TurbineRotorBlockEntity rotor)) {
                    helper.fail("no rotor at " + blade);
                    return;
                }
                List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
                boolean added = rotor.addToGoggleTooltip(tooltip, false);
                helper.assertTrue(!added || !tooltip.isEmpty(), "a loose blade said it added goggle lines but added "
                        + "none, which crashes Create's overlay");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void anyBladingEncasesWithItsEndsAndPortsInPlace(GameTestHelper helper) {
        int k = 0;
        for (TurbineSize size : TurbineSize.PRESETS.values()) {
            BlockPos chest = new BlockPos(1, 5 + (k % 3) * 9, k < 3 ? 4 : 12);
            k++;
            TurbineSteamChestBlockEntity built = build(helper, chest, Direction.EAST, size);
            TurbineLayout layout = built.layout();
            helper.assertTrue(layout.size().equals(size), "the blading counts up to " + size + ", got " + layout.size());
            BlockPos at = helper.absolutePos(chest);
            helper.assertTrue(helper.getLevel().getBlockState(at).is(SplittheAtom.TURBINE_STEAM_CHEST.get()),
                    "the steam chest goes on the upstream end by itself");
            helper.assertTrue(helper.getLevel().getBlockState(layout.hood()).is(SplittheAtom.TURBINE_EXHAUST_HOOD.get()),
                    "and the exhaust hood on the downstream end");
            helper.assertTrue(layout.inletPort().equals(at.above(layout.radius(0) + 1)),
                    "the steam inlet sits on top of the steam chest's casing");
            helper.assertTrue(layout.exhaustPort().equals(layout.hood().below(layout.radius(layout.length() - 1) + 1)),
                    "the exhaust sits under the exhaust hood's casing");
            helper.assertTrue(helper.getLevel().getBlockState(layout.inletPort()).is(SplittheAtom.TURBINE_STEAM_INLET.get())
                    && helper.getLevel().getBlockState(layout.exhaustPort()).is(SplittheAtom.TURBINE_STEAM_EXHAUST.get()),
                    "both ports are put in place");
            helper.assertTrue(helper.getLevel().getBlockState(layout.inletPort()).getValue(TurbinePortBlock.FACING)
                    == layout.flow().getClockWise(), "the inlet's governor sits square to the flow");
            for (TurbineLayout.CasingCell cell : layout.casingCells()) {
                helper.assertTrue(helper.getLevel().getBlockState(cell.pos()).is(SplittheAtom.TURBINE_CASING.get()),
                        "casing goes all round the rotor at " + cell.pos());
                helper.assertTrue(TurbineStructure.controllerOf(helper.getLevel(), cell.pos()) != null,
                        "and leads back to the steam chest");
            }
            for (int i = 0; i < layout.length(); i++) {
                BlockState part = helper.getLevel().getBlockState(layout.axial(i));
                helper.assertTrue(part.getValue(TurbinePartBlock.ASSEMBLED), "every part on the axis is assembled");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void bladingInTheWrongOrderDoesNotEncase(GameTestHelper helper) {
        BlockPos start = helper.absolutePos(CHEST).east();
        Direction east = Direction.EAST;
        BlockState hpVanes = SplittheAtom.TURBINE_HP_VANES.get().defaultBlockState();
        BlockState hp = SplittheAtom.TURBINE_HP_STAGE.get().defaultBlockState();
        BlockState lpVanes = SplittheAtom.TURBINE_LP_VANES.get().defaultBlockState();
        BlockState lp = SplittheAtom.TURBINE_LP_STAGE.get().defaultBlockState();
        line(helper, start, east, lp, hp);
        assertFails(helper, start, "low pressure before high");
        line(helper, start, east, hpVanes, lp);
        assertFails(helper, start, "high pressure vanes in front of a low pressure stage");
        line(helper, start, east, hp, hpVanes);
        assertFails(helper, start, "vanes with no stage after them");
        line(helper, start, east, hpVanes, hpVanes, hp);
        assertFails(helper, start, "two rows of vanes");
        line(helper, start, east, hpVanes, lpVanes);
        assertFails(helper, start, "vanes with no stage at all");
        line(helper, start, east, hp, lp.setValue(TurbinePartBlock.FACING, Direction.WEST));
        assertFails(helper, start, "a stage facing the wrong way");
        line(helper, start, east, hpVanes, hp, lpVanes, lp);
        helper.getLevel().setBlockAndUpdate(start.east(3).above(2), Blocks.STONE.defaultBlockState());
        assertFails(helper, start, "stone in the casing");
        helper.getLevel().setBlockAndUpdate(start.east(3).above(2), Blocks.AIR.defaultBlockState());
        ItemStack few = new ItemStack(SplittheAtom.STEEL_CASING_ITEM.get(), 3);
        helper.assertTrue(TurbineStructure.encase(helper.getLevel(), start, few, false).layout() == null
                && few.getCount() == 3, "four blocks of blading won't encase with three Steel Casing");
        ItemStack enough = new ItemStack(SplittheAtom.STEEL_CASING_ITEM.get(), 10);
        helper.assertTrue(TurbineStructure.encase(helper.getLevel(), start.east(2), enough, false).layout() != null
                && enough.getCount() == 6, "with enough, clicking any of it encases it all, one Steel Casing a block");
        helper.succeed();
    }

    private static void line(GameTestHelper helper, BlockPos start, Direction flow, BlockState... blading) {
        for (int i = -1; i < 8; i++) {
            helper.getLevel().setBlockAndUpdate(start.relative(flow, i), Blocks.AIR.defaultBlockState());
        }
        int i = 0;
        for (BlockState part : blading) {
            BlockState placed = part.getValue(TurbinePartBlock.FACING) == Direction.NORTH
                    ? part.setValue(TurbinePartBlock.FACING, flow) : part;
            helper.getLevel().setBlockAndUpdate(start.relative(flow, i++), placed);
        }
    }

    private static void assertFails(GameTestHelper helper, BlockPos start, String what) {
        TurbineStructure.Survey survey = TurbineStructure.survey(helper.getLevel(), start);
        helper.assertTrue(survey.layout() == null && survey.problem() != null, what + " shouldn't make a turbine");
        helper.assertTrue(TurbineStructure.encase(helper.getLevel(), start, ItemStack.EMPTY, true).layout() == null,
                what + " shouldn't encase");
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 500)
    public static void stagesWithoutGuideVanesCatchFarLessOfTheWork(GameTestHelper helper) {
        TurbineSteamChestBlockEntity vaned = build(helper, new BlockPos(2, 6, 4), Direction.EAST, TurbineSize.STANDARD);
        TurbineSteamChestBlockEntity bare = build(helper, new BlockPos(2, 18, 11), Direction.EAST,
                TurbineSize.PRESETS.get("standard_without_vanes"));
        ReinforcedTankBlockEntity[] tanks = { tank(helper, vaned.layout().inletPort().above()),
                tank(helper, bare.layout().inletPort().above()), tank(helper, vaned.layout().exhaustPort().below()),
                tank(helper, bare.layout().exhaustPort().below()) };
        helper.onEachTick(() -> {
            holdSupply(tanks[0], SUPPLY_KPA);
            holdSupply(tanks[1], SUPPLY_KPA);
            holdCondenser(tanks[2]);
            holdCondenser(tanks[3]);
        });
        helper.runAfterDelay(400L, () -> {
            double withVanes = vaned.steam().shaftKw() / Math.max(1, vaned.steam().hpFlow());
            double without = bare.steam().shaftKw() / Math.max(1, bare.steam().hpFlow());
            helper.assertTrue(withVanes > 0.0D && without < withVanes * 0.4D,
                    "the same steam through stages without their vanes should give well under half the power, "
                            + Math.round(without * 100) / 100.0 + " against " + Math.round(withVanes * 100) / 100.0
                            + " kW per mB/t");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 500)
    public static void aTurbineCanBeAllHighOrAllLowPressure(GameTestHelper helper) {
        TurbineSteamChestBlockEntity high = build(helper, new BlockPos(2, 6, 4), Direction.EAST, TurbineSize.HIGH_PRESSURE);
        TurbineSteamChestBlockEntity low = build(helper, new BlockPos(2, 18, 11), Direction.EAST, TurbineSize.LOW_PRESSURE);
        ReinforcedTankBlockEntity[] tanks = { tank(helper, high.layout().inletPort().above()),
                tank(helper, low.layout().inletPort().above()), tank(helper, high.layout().exhaustPort().below()),
                tank(helper, low.layout().exhaustPort().below()) };
        helper.onEachTick(() -> {
            holdSupply(tanks[0], SUPPLY_KPA);
            holdSupply(tanks[1], 1000.0D);
            holdCondenser(tanks[2]);
            holdCondenser(tanks[3]);
        });
        helper.runAfterDelay(400L, () -> {
            helper.assertTrue(high.steam().hpFlow() > 0 && high.steam().lpFlow() == 0 && hood(helper, high).getSpeed() != 0.0F,
                    "a high pressure turbine runs on reactor steam, " + high.steam().hpFlow() + " mB/t");
            helper.assertTrue(low.steam().lpFlow() > 0 && low.steam().hpFlow() == 0 && hood(helper, low).getSpeed() != 0.0F,
                    "a low pressure turbine runs on a fired boiler's steam, " + low.steam().lpFlow() + " mB/t");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 500)
    public static void steamGoesThroughBothSectionsAndNoneIsLost(GameTestHelper helper) {
        TurbineSteamChestBlockEntity chest = build(helper, CHEST, Direction.EAST, TurbineSize.STANDARD);
        TurbineLayout layout = chest.layout();
        ReinforcedTankBlockEntity supply = tank(helper, layout.inletPort().above());
        ReinforcedTankBlockEntity condenser = tank(helper, layout.exhaustPort().below());
        long[] totals = { 0L, 0L };
        helper.onEachTick(() -> {
            totals[0] += holdSupply(supply, SUPPLY_KPA);
            totals[1] += holdCondenser(condenser);
        });
        helper.runAfterDelay(400L, () -> {
            TurbineSteamPath steam = chest.steam();
            helper.assertTrue(steam.hpFlow() > 0 && steam.lpFlow() > 0,
                    "steam should be going through both sections, " + steam.hpFlow() + " and " + steam.lpFlow() + " mB/t");
            helper.assertTrue(steam.inletPressure() > steam.crossoverPressure()
                    && steam.crossoverPressure() > steam.hoodPressure(),
                    "the pressure should drop through each section: " + Math.round(steam.inletPressure()) + " > "
                            + Math.round(steam.crossoverPressure()) + " > " + Math.round(steam.hoodPressure()) + " kPa");
            helper.assertTrue(steam.hpKw() > 0.0D && steam.lpKw() > 0.0D, "and both sections do work");
            long drawn = totals[0] - supply.getSteamAmount() - supply.vesselInventory().getFluidAmount();
            long condensed = totals[1] + condenser.getSteamAmount() + condenser.vesselInventory().getFluidAmount();
            helper.assertTrue(drawn > 10000L && drawn == condensed + steam.held(),
                    "every mB drawn from the supply has reached the condenser or is still inside: drawn " + drawn
                            + ", at the condenser " + condensed + ", inside " + steam.held());
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 1400)
    public static void aBlockedExhaustStopsTheTurbineUntilItIsCleared(GameTestHelper helper) {
        TurbineSteamChestBlockEntity chest = build(helper, CHEST, Direction.EAST, TurbineSize.LOW_PRESSURE);
        TurbineLayout layout = chest.layout();
        ReinforcedTankBlockEntity supply = tank(helper, layout.inletPort().above());
        BlockPos condenserPos = layout.exhaustPort().below();
        helper.getLevel().setBlockAndUpdate(condenserPos, Blocks.STONE.defaultBlockState());
        ReinforcedTankBlockEntity[] condenser = { null };
        long[] admittedLate = { 0L };
        helper.onEachTick(() -> {
            holdSupply(supply, 1000.0D);
            if (condenser[0] != null) {
                holdCondenser(condenser[0]);
            }
            admittedLate[0] += chest.steam().admitted();
        });
        helper.runAfterDelay(300L, () -> admittedLate[0] = 0L);
        helper.runAfterDelay(600L, () -> {
            TurbineGeneratorBlockEntity hood = hood(helper, chest);
            helper.assertTrue(chest.steam().hood() >= TurbineSize.LOW_PRESSURE.hoodCapacity() * 0.9D,
                    "with nowhere to go the exhaust hood fills, " + chest.steam().hood() + " mB");
            helper.assertTrue(admittedLate[0] < 300L * TurbineSize.LOW_PRESSURE.designFlow() / 100L,
                    "and the turbine all but stops drawing steam, " + admittedLate[0] + " mB in the last 300 ticks");
            helper.assertTrue(hood.getSpeed() == 0.0F && hood.calculateAddedStressCapacity() == 0.0F,
                    "so the rotor stops and makes nothing, " + hood.getSpeed() + " RPM");
            condenser[0] = tank(helper, condenserPos);
        });
        helper.runAfterDelay(1100L, () -> {
            TurbineGeneratorBlockEntity hood = hood(helper, chest);
            helper.assertTrue(chest.steam().lpFlow() > 0 && chest.steam().exhausted() > 0,
                    "with the exhaust piped to a condenser the steam flows again");
            helper.assertTrue(hood.getSpeed() != 0.0F && hood.calculateAddedStressCapacity() > 0.0F,
                    "and the rotor turns again, " + hood.getSpeed() + " RPM");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 500)
    public static void anExhaustOpenToTheAirVentsItsSteamThere(GameTestHelper helper) {
        TurbineSteamChestBlockEntity chest = build(helper, CHEST, Direction.EAST, TurbineSize.LOW_PRESSURE);
        ReinforcedTankBlockEntity supply = tank(helper, chest.layout().inletPort().above());
        long[] vented = { 0L };
        helper.onEachTick(() -> {
            holdSupply(supply, 1000.0D);
            vented[0] += chest.steam().exhausted();
        });
        helper.runAfterDelay(300L, () -> {
            TurbineGeneratorBlockEntity hood = hood(helper, chest);
            helper.assertTrue(chest.ports().exhaustStatus() == TurbinePorts.Status.VENTING,
                    "with nothing on the exhaust port it should vent to the air, it reads "
                            + chest.ports().exhaustStatus());
            helper.assertTrue(vented[0] > 1000L, "and steam should leave through it, " + vented[0] + " mB");
            helper.assertTrue(chest.steam().hood() < TurbineSize.LOW_PRESSURE.hoodCapacity() * 0.9D,
                    "so the hood never fills, " + chest.steam().hood() + " mB");
            helper.assertTrue(hood.getSpeed() != 0.0F, "and the rotor turns on the air back-pressure");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void steamLeavesAnOpenPipeOnItsOwnPressure(GameTestHelper helper) {
        BlockPos ventedPos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos sealedPos = helper.absolutePos(new BlockPos(10, 2, 3));
        ReinforcedTankBlockEntity vented = tank(helper, ventedPos);
        ReinforcedTankBlockEntity sealed = tank(helper, sealedPos);
        helper.getLevel().setBlockAndUpdate(ventedPos.above(), SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        helper.getLevel().setBlockAndUpdate(ventedPos.above(2), SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        long[] lost = { 0L, 0L };
        int[] ticks = { 0 };
        helper.onEachTick(() -> {
            if (ticks[0]++ < 20) {
                return;
            }
            lost[0] += holdSupply(vented, 1000.0D);
            lost[1] += holdSupply(sealed, 1000.0D);
        });
        helper.runAfterDelay(220L, () -> {
            helper.assertTrue(lost[0] > lost[1] + 1000L, "a pipe left open on a pressurised tank should blow its "
                    + "steam out with no pump, it lost " + lost[0] + " mB against " + lost[1] + " sealed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void noSteamNoPower(GameTestHelper helper) {
        TurbineSteamChestBlockEntity chest = build(helper, CHEST, Direction.EAST, TurbineSize.COMPACT);
        tank(helper, chest.layout().exhaustPort().below());
        helper.runAfterDelay(200L, () -> {
            TurbineGeneratorBlockEntity hood = hood(helper, chest);
            helper.assertTrue(hood.getSpeed() == 0.0F && hood.rotor().powerKw() == 0.0D,
                    "an assembled turbine with nothing on its inlet stands still");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 500)
    public static void moreSteamPressureMeansMorePower(GameTestHelper helper) {
        TurbineSteamChestBlockEntity low = build(helper, new BlockPos(2, 6, 4), Direction.EAST, TurbineSize.STANDARD);
        TurbineSteamChestBlockEntity high = build(helper, new BlockPos(2, 18, 11), Direction.EAST, TurbineSize.STANDARD);
        ReinforcedTankBlockEntity lowSupply = tank(helper, low.layout().inletPort().above());
        ReinforcedTankBlockEntity highSupply = tank(helper, high.layout().inletPort().above());
        ReinforcedTankBlockEntity lowSink = tank(helper, low.layout().exhaustPort().below());
        ReinforcedTankBlockEntity highSink = tank(helper, high.layout().exhaustPort().below());
        helper.onEachTick(() -> {
            holdSupply(lowSupply, 2000.0D);
            holdSupply(highSupply, SUPPLY_KPA);
            holdCondenser(lowSink);
            holdCondenser(highSink);
        });
        helper.runAfterDelay(400L, () -> {
            TurbineGeneratorBlockEntity a = hood(helper, low);
            TurbineGeneratorBlockEntity b = hood(helper, high);
            double lowSu = a.rotor().stressUnits();
            double highSu = b.rotor().stressUnits();
            helper.assertTrue(low.steam().hpFlow() < high.steam().hpFlow(),
                    "a weaker supply pushes less steam through, " + low.steam().hpFlow() + " against "
                            + high.steam().hpFlow() + " mB/t");
            helper.assertTrue(lowSu > 0.0D && lowSu < highSu && Math.abs(a.getSpeed()) <= Math.abs(b.getSpeed()),
                    "and gives less power at no more speed: " + Math.round(lowSu) + " SU at " + a.getSpeed()
                            + " RPM against " + Math.round(highSu) + " SU at " + b.getSpeed() + " RPM");
            helper.assertTrue(Math.abs(b.getSpeed()) <= TurbineSize.STANDARD.ratedRpm(),
                    "and the governor holds the rotor to its rated speed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 500)
    public static void theRotorTurnsTheWayTheSteamDrivesIt(GameTestHelper helper) {
        TurbineSteamChestBlockEntity east = build(helper, new BlockPos(2, 6, 4), Direction.EAST, TurbineSize.LOW_PRESSURE);
        TurbineSteamChestBlockEntity west = build(helper, new BlockPos(13, 18, 11), Direction.WEST, TurbineSize.LOW_PRESSURE);
        ReinforcedTankBlockEntity[] tanks = { tank(helper, east.layout().inletPort().above()),
                tank(helper, west.layout().inletPort().above()), tank(helper, east.layout().exhaustPort().below()),
                tank(helper, west.layout().exhaustPort().below()) };
        helper.onEachTick(() -> {
            holdSupply(tanks[0], 1000.0D);
            holdSupply(tanks[1], 1000.0D);
            holdCondenser(tanks[2]);
            holdCondenser(tanks[3]);
        });
        helper.runAfterDelay(300L, () -> {
            float eastSpeed = hood(helper, east).getSpeed();
            float westSpeed = hood(helper, west).getSpeed();
            helper.assertTrue(eastSpeed < 0.0F && westSpeed > 0.0F,
                    "steam going east turns the rotor one way about the X axis, going west the other: "
                            + eastSpeed + " and " + westSpeed + " RPM");
            helper.assertTrue(eastSpeed == -westSpeed, "at the same speed, as the turbines are mirror images");
            for (int i = 1; i < TurbineSize.LOW_PRESSURE.length(); i++) {
                KineticBlockEntity part = (KineticBlockEntity) helper.getLevel().getBlockEntity(east.layout().axial(i));
                helper.assertTrue(part.getSpeed() == eastSpeed, "every stage and the shaft through every row of vanes "
                        + "turns with the rotor");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 500)
    public static void theShaftDrivesCreateMachinery(GameTestHelper helper) {
        TurbineSteamChestBlockEntity chest = build(helper, CHEST, Direction.EAST, TurbineSize.STANDARD);
        TurbineLayout layout = chest.layout();
        ReinforcedTankBlockEntity supply = tank(helper, layout.inletPort().above());
        ReinforcedTankBlockEntity condenser = tank(helper, layout.exhaustPort().below());
        BlockPos shaft = layout.shaftOutput();
        helper.getLevel().setBlockAndUpdate(shaft, AllBlocks.SHAFT.getDefaultState()
                .setValue(ShaftBlock.AXIS, Direction.Axis.X));
        helper.getLevel().setBlockAndUpdate(shaft.east(), AllBlocks.ENCASED_FAN.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.EAST));
        helper.onEachTick(() -> {
            holdSupply(supply, SUPPLY_KPA);
            holdCondenser(condenser);
        });
        helper.runAfterDelay(400L, () -> {
            TurbineGeneratorBlockEntity hood = hood(helper, chest);
            KineticBlockEntity fan = (KineticBlockEntity) helper.getLevel().getBlockEntity(shaft.east());
            helper.assertTrue(fan != null && fan.getSpeed() != 0.0F && !fan.isOverStressed(),
                    "a fan on the shaft out of the exhaust hood should run, " + (fan == null ? "-" : fan.getSpeed()));
            helper.assertTrue(Math.abs(fan.getSpeed()) == Math.abs(hood.getSpeed()), "at the rotor's speed");
            double su = hood.calculateAddedStressCapacity() * Math.abs(hood.getSpeed());
            helper.assertTrue(Math.abs(su - hood.rotor().stressUnits()) < su * 0.05D + 1.0D,
                    "and the network gets the steam's power, " + Math.round(su) + " SU against "
                            + Math.round(hood.rotor().stressUnits()));
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void pumpsCanPushSteamInAndDrawItOff(GameTestHelper helper) {
        TurbineSteamChestBlockEntity chest = build(helper, CHEST, Direction.EAST, TurbineSize.COMPACT);
        TurbineLayout layout = chest.layout();
        helper.getLevel().setBlockAndUpdate(layout.exhaustPort().below(), Blocks.STONE.defaultBlockState());
        IFluidHandler inlet = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, layout.inletPort(),
                Direction.UP);
        IFluidHandler exhaust = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, layout.exhaustPort(),
                Direction.DOWN);
        helper.assertTrue(inlet != null && exhaust != null, "both ports take a pipe on their open end");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, layout.inletPort(),
                Direction.NORTH) == null, "and nowhere else");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                layout.casingCells().get(0).pos(), Direction.UP) == null, "the casing takes no pipes at all");
        int pushed = inlet.fill(new FluidStack(StaFluids.STEAM.get(), 50), FluidAction.EXECUTE);
        helper.assertTrue(pushed == 50 && chest.steam().chest() == 50, "steam pumped into the inlet fills the chest");
        helper.assertTrue(inlet.drain(50, FluidAction.EXECUTE).isEmpty(), "but none comes back out of the inlet");
        helper.assertTrue(exhaust.fill(new FluidStack(StaFluids.STEAM.get(), 50), FluidAction.EXECUTE) == 0,
                "and nothing goes back up the exhaust");
        helper.runAfterDelay(100L, () -> {
            int inside = chest.steam().hood();
            helper.assertTrue(inside > 0, "the steam works its way through to the exhaust hood");
            int drawn = exhaust.drain(1000, FluidAction.EXECUTE).getAmount();
            helper.assertTrue(drawn == inside && chest.steam().hood() == 0, "where a pump can draw it off");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void breakingAStageOpensTheCasingAndGivesTheSteelCasingBack(GameTestHelper helper) {
        BlockPos start = helper.absolutePos(CHEST).east();
        List<TurbinePart> parts = TurbineSize.STANDARD.parts();
        for (int i = 1; i < parts.size() - 1; i++) {
            BlockState state = (parts.get(i).vanes() ? parts.get(i).highPressure() ? SplittheAtom.TURBINE_HP_VANES
                    : SplittheAtom.TURBINE_LP_VANES : parts.get(i).highPressure() ? SplittheAtom.TURBINE_HP_STAGE
                            : SplittheAtom.TURBINE_LP_STAGE).get().defaultBlockState()
                    .setValue(TurbinePartBlock.FACING, Direction.EAST);
            helper.getLevel().setBlockAndUpdate(start.east(i - 1), state);
        }
        ItemStack casing = new ItemStack(SplittheAtom.STEEL_CASING_ITEM.get(), 16);
        TurbineLayout layout = TurbineStructure.encase(helper.getLevel(), start.east(3), casing, false).layout();
        helper.assertTrue(layout != null && casing.getCount() == 8, "eight blocks of blading take eight Steel Casing");
        TurbineSteamChestBlockEntity chest = (TurbineSteamChestBlockEntity) helper.getLevel().getBlockEntity(layout.chest());
        chest.fillFromInlet(100, true);
        helper.getLevel().destroyBlock(layout.axial(4), true);
        helper.runAfterDelay(2L, () -> {
            helper.assertTrue(!chest.isAssembled() && chest.steam().held() == 0, "the turbine comes apart");
            for (TurbineLayout.CasingCell cell : layout.casingCells()) {
                helper.assertTrue(helper.getLevel().getBlockState(cell.pos()).isAir(), "its casing goes");
            }
            helper.assertTrue(helper.getLevel().getBlockState(layout.inletPort()).isAir()
                    && helper.getLevel().getBlockState(layout.exhaustPort()).isAir(), "and its ports");
            helper.assertTrue(helper.getLevel().getBlockState(layout.chest()).isAir()
                    && helper.getLevel().getBlockState(layout.hood()).isAir(), "and the steam chest and the exhaust hood");
            for (int i = 1; i < layout.length() - 1; i++) {
                BlockState part = helper.getLevel().getBlockState(layout.axial(i));
                helper.assertTrue(i == 4 ? part.isAir() : !part.getValue(TurbinePartBlock.ASSEMBLED),
                        "and the blading that is left stands unencased");
            }
            int returned = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(layout.chest()).inflate(12.0D),
                    item -> item.getItem().is(SplittheAtom.STEEL_CASING_ITEM.get()))
                    .stream().mapToInt(item -> item.getItem().getCount()).sum();
            helper.assertTrue(returned == 8, "the eight Steel Casing come back, " + returned);
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void guideVanesTurnEndForEndAndPlaceEitherWay(GameTestHelper helper) {
        BlockPos rotor = helper.absolutePos(CHEST).east();
        helper.getLevel().setBlockAndUpdate(rotor, SplittheAtom.TURBINE_HP_STAGE.get().defaultBlockState()
                .setValue(TurbinePartBlock.FACING, Direction.EAST));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockHitResult westFace = new BlockHitResult(Vec3.atCenterOf(rotor.west()), Direction.WEST, rotor, false);
        ItemStack vanes = new ItemStack(SplittheAtom.TURBINE_HP_VANES.get());
        BlockState copied = SplittheAtom.TURBINE_HP_VANES.get().getStateForPlacement(
                new BlockPlaceContext(player, InteractionHand.MAIN_HAND, vanes, westFace));
        helper.assertTrue(copied.getValue(TurbinePartBlock.FACING) == Direction.EAST,
                "vanes set against a rotor take its flow, read " + copied);
        player.setShiftKeyDown(true);
        BlockState reversed = SplittheAtom.TURBINE_HP_VANES.get().getStateForPlacement(
                new BlockPlaceContext(player, InteractionHand.MAIN_HAND, vanes, westFace));
        helper.assertTrue(reversed.getValue(TurbinePartBlock.FACING) == Direction.WEST,
                "and sneaking sets them the other way, read " + reversed);

        BlockPos placed = rotor.west();
        helper.getLevel().setBlockAndUpdate(placed, reversed);
        BlockState before = helper.getLevel().getBlockState(placed);
        ((TurbineVanesBlock) before.getBlock()).onWrenched(before, new UseOnContext(helper.getLevel(), null,
                InteractionHand.MAIN_HAND, ItemStack.EMPTY, new BlockHitResult(Vec3.atCenterOf(placed), Direction.UP,
                        placed, false)));
        BlockState after = helper.getLevel().getBlockState(placed);
        helper.assertTrue(after.getValue(TurbinePartBlock.FACING) == Direction.EAST,
                "a wrench turns loose vanes end for end, read " + after);
        helper.succeed();
    }
}
