package net.multyfora.sta.turbine;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.TurbinePlantDemo;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.TurbineCasingCapBlock.Role;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class TurbineCapTest {

    private static final int Y = 5;
    private static final int Z = 8;
    private static final BlockPos INLET = at(2);
    private static final BlockPos SMALL = at(3);
    private static final BlockPos SECOND = at(4);
    private static final BlockPos EXHAUST = at(5);
    private static final BlockPos SUPPLY = at(1);
    private static final BlockPos EXHAUST_PORT = new BlockPos(5, Y - 1, Z);
    private static final BlockPos EXHAUST_MOUTH = new BlockPos(6, Y - 1, Z);

    private static BlockPos at(int x) {
        return new BlockPos(x, Y, Z);
    }

    private static void standLine(GameTestHelper helper, boolean bigSecond) {
        helper.setBlock(SMALL, SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.AXIS, Direction.Axis.X).setValue(SmallTurbineBlock.STAGES, 4));
        BlockState second = bigSecond
                ? SplittheAtom.BIG_TURBINE.get().defaultBlockState()
                : SplittheAtom.SMALL_TURBINE.get().defaultBlockState().setValue(SmallTurbineBlock.STAGES, 4);
        helper.setBlock(SECOND, second.setValue(SmallTurbineBlock.AXIS, Direction.Axis.X));
        SmallTurbineBlock.encaseLine(helper.getLevel(), helper.absolutePos(SMALL));
    }

    private static BlockState cap(GameTestHelper helper, BlockPos end, Direction facing, Role role) {
        return SplittheAtom.TURBINE_CASING_CAP.get().defaultBlockState()
                .setValue(TurbineCasingCapBlock.FACING, facing)
                .setValue(TurbineCasingCapBlock.SIZE, helper.getBlockState(end).getValue(SmallTurbineBlock.CASING))
                .setValue(TurbineCasingCapBlock.ROLE, role);
    }

    private static void sealedLine(GameTestHelper helper) {
        standLine(helper, true);
        helper.setBlock(INLET, cap(helper, SMALL, Direction.WEST, Role.INLET));
        helper.setBlock(EXHAUST, cap(helper, SECOND, Direction.EAST, Role.EXHAUST));
    }

    private static ReinforcedTankBlockEntity heldSupply(GameTestHelper helper, double pressure) {
        ReinforcedTankBlockEntity supply = supply(helper, pressure, 4000);
        ReinforcedFluidTank contents = supply.vesselInventory();
        double kelvin = WaterPhysics.boilingPointKelvin(pressure) + 5.0D;
        helper.onEachTick(() -> {
            supply.setPressure(pressure);
            supply.setTemperature(kelvin);
            if (contents.getSteamAmount() < 2000) {
                contents.fillSteam(4000, FluidAction.EXECUTE);
            }
        });
        return supply;
    }

    private static ReinforcedTankBlockEntity supply(GameTestHelper helper, double pressure, int steam) {
        helper.setBlock(SUPPLY, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        ReinforcedTankBlockEntity supply = tank(helper, SUPPLY);
        ReinforcedFluidTank contents = supply.vesselInventory();
        contents.fill(new FluidStack(Fluids.WATER, steam), FluidAction.EXECUTE);
        contents.vaporise(steam);
        supply.setPressure(pressure);
        supply.setTemperature(WaterPhysics.boilingPointKelvin(pressure) + 5.0D);
        return supply;
    }

    private static ReinforcedTankBlockEntity condenser(GameTestHelper helper) {
        helper.setBlock(EXHAUST_MOUTH, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        ReinforcedTankBlockEntity condenser = tank(helper, EXHAUST_MOUTH);
        condenser.setPressure(HeatTuning.AMBIENT_PRESSURE);
        condenser.setTemperature(HeatTuning.AMBIENT_TEMPERATURE);
        return condenser;
    }

    private static ReinforcedTankBlockEntity tank(GameTestHelper helper, BlockPos pos) {
        return (ReinforcedTankBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static TurbineCasingCapBlockEntity capAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof TurbineCasingCapBlockEntity cap
                ? cap : null;
    }

    private static SmallTurbineBlockEntity turbineAt(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof SmallTurbineBlockEntity turbine
                ? turbine : null;
    }

    private static boolean isCap(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).is(SplittheAtom.TURBINE_CASING_CAP.get());
    }

    private static void click(GameTestHelper helper, Player player, BlockPos pos, Direction face) {
        BlockPos absolute = helper.absolutePos(pos);
        Vec3 hit = Vec3.atCenterOf(absolute).add(face.getStepX() * 0.5D, face.getStepY() * 0.5D,
                face.getStepZ() * 0.5D);
        helper.useBlock(pos, player, new BlockHitResult(hit, face, absolute, false));
    }

    private static Player holding(GameTestHelper helper, ItemStack stack) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return player;
    }

    private static String describe(TurbineCasingCapBlockEntity inlet) {
        return " [status " + inlet.getStatus() + ", flow " + inlet.getFlowRate() + " mB/t, rotor "
                + inlet.getRotorRpm() + " rpm, " + inlet.getPowerKw() + " kW, " + inlet.getStress()
                + " SU, supply " + inlet.getSupplyPressure() + " kPa, back " + inlet.getBackPressure()
                + " kPa, tripped " + inlet.isTripped() + "]";
    }

    @GameTest(template = "empty16x32x16")
    public static void aCapGoesOverTheShaftWhereverTheEndIsClicked(GameTestHelper helper) {
        standLine(helper, true);
        Player player = holding(helper, new ItemStack(SplittheAtom.TURBINE_CASING_CAP_ITEM.get(), 2));

        click(helper, player, new BlockPos(3, Y + 2, Z + 1), Direction.WEST);

        helper.assertTrue(isCap(helper, INLET), "the cap should have gone over the shaft at " + INLET);
        BlockState state = helper.getBlockState(INLET);
        helper.assertTrue(state.getValue(TurbineCasingCapBlock.FACING) == Direction.WEST,
                "the cap should face out of the line");
        helper.assertTrue(state.getValue(TurbineCasingCapBlock.SIZE) == TurbineCasing.MEDIUM,
                "the cap should match the medium casing behind it");
        helper.assertTrue(state.getValue(TurbineCasingCapBlock.ROLE) == Role.INLET,
                "the end with the small blades should take the steam in");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "one cap should have been used");
        BlockPos corner = new BlockPos(2, Y + 3, Z - 3);
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(corner))
                instanceof TurbineCasingStructuralBlockEntity structure
                && helper.absolutePos(INLET).equals(structure.getMaster()),
                "the cap should close off the whole end of the casing, out to " + corner);
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void theSecondCapTakesTheOtherJob(GameTestHelper helper) {
        standLine(helper, true);
        Player player = holding(helper, new ItemStack(SplittheAtom.TURBINE_CASING_CAP_ITEM.get(), 2));

        click(helper, player, SMALL, Direction.WEST);
        click(helper, player, SECOND, Direction.EAST);

        helper.assertTrue(isCap(helper, EXHAUST), "the second cap should close the east end");
        helper.assertTrue(helper.getBlockState(EXHAUST).getValue(TurbineCasingCapBlock.ROLE) == Role.EXHAUST,
                "the second cap should be the exhaust");
        helper.assertTrue(helper.getBlockState(EXHAUST).getValue(TurbineCasingCapBlock.SIZE) == TurbineCasing.BIG,
                "the exhaust should match the big casing");
        TurbineLine line = TurbineLine.trace(helper.getLevel(), helper.absolutePos(INLET),
                helper.getBlockState(INLET));
        helper.assertTrue(line.sealed(), "both ends capped should seal the line, reading " + line.status());
        helper.assertTrue(line.sections().size() == 2, "the line should run through both turbines");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void theFirstCapOnTheBigEndBecomesTheExhaust(GameTestHelper helper) {
        standLine(helper, true);
        Player player = holding(helper, new ItemStack(SplittheAtom.TURBINE_CASING_CAP_ITEM.get(), 1));

        click(helper, player, SECOND, Direction.EAST);

        helper.assertTrue(isCap(helper, EXHAUST), "the cap should go on the big end");
        helper.assertTrue(helper.getBlockState(EXHAUST).getValue(TurbineCasingCapBlock.ROLE) == Role.EXHAUST,
                "the end with the big low-pressure blades should let the steam out");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void aCapNeedsAnEncasedEnd(GameTestHelper helper) {
        helper.setBlock(SMALL, SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.AXIS, Direction.Axis.X));
        Player player = holding(helper, new ItemStack(SplittheAtom.TURBINE_CASING_CAP_ITEM.get(), 1));

        click(helper, player, SMALL, Direction.WEST);

        helper.assertTrue(!isCap(helper, INLET), "a bare turbine has no casing for a cap to close");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "the cap should not have been used");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void aCapWontGoOnWhereItsFaceIsBlocked(GameTestHelper helper) {
        standLine(helper, true);
        helper.setBlock(new BlockPos(2, Y + 2, Z), Blocks.STONE.defaultBlockState());
        Player player = holding(helper, new ItemStack(SplittheAtom.TURBINE_CASING_CAP_ITEM.get(), 1));

        click(helper, player, SMALL, Direction.WEST);

        helper.assertTrue(!isCap(helper, INLET), "a cap can't seal an end with something in the way");
        helper.assertTrue(helper.getBlockState(new BlockPos(2, Y + 2, Z)).is(Blocks.STONE),
                "and should leave the obstruction alone");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void wrenchingACapTurnsTheFlowAround(GameTestHelper helper) {
        sealedLine(helper);
        Player player = holding(helper, AllItems.WRENCH.asStack());

        click(helper, player, new BlockPos(2, Y + 1, Z), Direction.WEST);

        helper.assertTrue(helper.getBlockState(INLET).getValue(TurbineCasingCapBlock.ROLE) == Role.EXHAUST,
                "the old inlet should now be the exhaust");
        helper.assertTrue(helper.getBlockState(EXHAUST).getValue(TurbineCasingCapBlock.ROLE) == Role.INLET,
                "and the old exhaust the inlet");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void strippingTheCasingTakesTheCapsOff(GameTestHelper helper) {
        sealedLine(helper);
        Player player = holding(helper, AllItems.WRENCH.asStack());
        player.setShiftKeyDown(true);

        click(helper, player, SMALL, Direction.UP);

        helper.assertTrue(helper.getBlockState(SMALL).getValue(SmallTurbineBlock.CASING) == TurbineCasing.NONE,
                "the casing should have come off");
        helper.assertTrue(!isCap(helper, INLET) && !isCap(helper, EXHAUST),
                "and the caps with it, since there is nothing left for them to close");
        helper.assertTrue(!helper.getBlockState(new BlockPos(2, Y + 1, Z))
                .is(SplittheAtom.TURBINE_CASING_STRUCTURE.get()), "the inlet's face should be gone too");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void breakingPartOfACapTakesOnlyTheCapOff(GameTestHelper helper) {
        sealedLine(helper);

        helper.destroyBlock(new BlockPos(2, Y + 1, Z + 1));

        helper.assertTrue(!isCap(helper, INLET), "breaking part of the cap's face should take the cap off");
        helper.assertTrue(isCap(helper, EXHAUST), "the other end should stay capped");
        helper.assertTrue(helper.getBlockState(SMALL).getValue(SmallTurbineBlock.CASING) != TurbineCasing.NONE,
                "and the turbines keep their casing");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16")
    public static void portsOnlyOpenOutward(GameTestHelper helper) {
        sealedLine(helper);
        var level = helper.getLevel();

        helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(INLET),
                Direction.WEST) != null, "the inlet's port should take a pipe on its outer face");
        helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(INLET),
                Direction.EAST) == null, "but nothing from inside the casing");
        helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(EXHAUST_PORT),
                Direction.EAST) != null, "the exhaust's port, below the shaft, should take a pipe");
        helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(EXHAUST),
                Direction.EAST) == null, "the exhaust's middle is the shaft's gland, not a port");
        helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(new BlockPos(2, Y + 1, Z)), Direction.WEST) == null,
                "the rest of a cap's face is solid");
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void aSealedLineRunsOnBoilerPressure(GameTestHelper helper) {
        sealedLine(helper);
        heldSupply(helper, 1000.0D);
        ReinforcedTankBlockEntity condenser = condenser(helper);
        helper.onEachTick(() -> {
            ReinforcedFluidTank contents = condenser.vesselInventory();
            if (contents.getFluidAmount() > 0) {
                contents.drain(contents.getFluidAmount(), FluidAction.EXECUTE);
            }
        });
        helper.setBlock(new BlockPos(6, Y, Z), AllBlocks.SHAFT.get().defaultBlockState()
                .setValue(ShaftBlock.AXIS, Direction.Axis.X));

        helper.runAfterDelay(250L, () -> {
            TurbineCasingCapBlockEntity inlet = capAt(helper, INLET);
            SmallTurbineBlockEntity head = turbineAt(helper, SMALL);
            SmallTurbineBlockEntity tail = turbineAt(helper, SECOND);
            helper.assertTrue(inlet.getStatus() == TurbineLine.Status.SEALED, "the line should be sealed"
                    + describe(inlet));
            helper.assertTrue(!inlet.isTripped(), "the line should not trip" + describe(inlet));
            helper.assertTrue(inlet.getFlowRate() > 20.0F,
                    "a 1 MPa boiler should push steam through on its own pressure" + describe(inlet));
            helper.assertTrue(inlet.getRotorRpm() > 0.0F, "the rotor should be turning" + describe(inlet));
            helper.assertTrue(head.getGeneratedSpeed() != 0.0F && tail.getGeneratedSpeed() == 0.0F,
                    "one section drives the shaft for the whole line, head " + head.getGeneratedSpeed()
                            + ", tail " + tail.getGeneratedSpeed());
            helper.assertTrue(tail.getSpeed() == head.getSpeed(),
                    "and the other turns with it, head " + head.getSpeed() + ", tail " + tail.getSpeed());
            double capacity = head.calculateAddedStressCapacity() * Math.abs(head.getGeneratedSpeed());
            helper.assertTrue(Math.abs(capacity - inlet.getStress()) <= inlet.getStress() * 0.01D + 1.0D,
                    "the shaft should carry the whole line's stress, " + capacity + " SU" + describe(inlet));
            helper.assertTrue(inlet.getStress() > 15000.0D,
                    "a small then big line on 1 MPa should make plenty of stress" + describe(inlet));
            helper.assertTrue(tail.getPowerKw() > 0.0D,
                    "the big low-pressure section should add its share, " + tail.getPowerKw() + " kW");

            KineticBlockEntity output = (KineticBlockEntity) helper.getLevel()
                    .getBlockEntity(helper.absolutePos(new BlockPos(6, Y, Z)));
            helper.assertTrue(output.getSpeed() == head.getSpeed(),
                    "the shaft should come out through the exhaust end, reading " + output.getSpeed());
            BlockPos face = new BlockPos(2, Y + 1, Z);
            helper.assertTrue(helper.getBlockState(face).getAnalogOutputSignal(helper.getLevel(),
                    helper.absolutePos(face)) > 0, "a comparator on the inlet's face should read the rotor");
            helper.assertTrue(condenser.getPressure() < HeatTuning.AMBIENT_PRESSURE,
                    "the cold tank on the exhaust should pull a vacuum, " + condenser.getPressure() + " kPa");
            helper.assertTrue(inlet.getBackPressure() < HeatTuning.AMBIENT_PRESSURE,
                    "which the line exhausts against" + describe(inlet));
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void theLineKeepsItsWater(GameTestHelper helper) {
        sealedLine(helper);
        ReinforcedTankBlockEntity supply = supply(helper, 1000.0D, 3000);
        ReinforcedTankBlockEntity condenser = condenser(helper);
        double kelvin = WaterPhysics.boilingPointKelvin(1000.0D) + 5.0D;
        helper.onEachTick(() -> {
            supply.setPressure(1000.0D);
            supply.setTemperature(kelvin);
        });

        helper.runAfterDelay(200L, () -> {
            TurbineCasingCapBlockEntity inlet = capAt(helper, INLET);
            TurbineCasingCapBlockEntity exhaust = capAt(helper, EXHAUST);
            double total = supply.vesselInventory().waterEquivalent()
                    + condenser.vesselInventory().waterEquivalent() + exhaust.getHoodSteam();
            helper.assertTrue(supply.vesselInventory().getSteamAmount() < 3000,
                    "the line should have drawn steam" + describe(inlet));
            helper.assertTrue(Math.abs(total - 3000.0D) < 2.0D,
                    "every mB the line took in should be in the condenser or the hood, accounted " + total);
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void anOpenExhaustBlowsOffIntoTheAir(GameTestHelper helper) {
        sealedLine(helper);
        heldSupply(helper, 1000.0D);

        helper.runAfterDelay(150L, () -> {
            TurbineCasingCapBlockEntity inlet = capAt(helper, INLET);
            TurbineCasingCapBlockEntity exhaust = capAt(helper, EXHAUST);
            helper.assertTrue(exhaust.getSink() == TurbineCasingCapBlockEntity.Sink.ATMOSPHERE,
                    "nothing on the exhaust port should vent it, reading " + exhaust.getSink());
            helper.assertTrue(!inlet.isTripped() && inlet.getRotorRpm() > 0.0F,
                    "a turbine can run exhausting to atmosphere" + describe(inlet));
            helper.assertTrue(Math.abs(inlet.getBackPressure() - HeatTuning.AMBIENT_PRESSURE) < 1.0D,
                    "against atmospheric pressure" + describe(inlet));
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void aBlockedExhaustTripsTheLine(GameTestHelper helper) {
        sealedLine(helper);
        heldSupply(helper, 1000.0D);
        helper.setBlock(EXHAUST_MOUTH, Blocks.STONE.defaultBlockState());

        helper.runAfterDelay(150L, () -> {
            TurbineCasingCapBlockEntity inlet = capAt(helper, INLET);
            helper.assertTrue(inlet.isTripped() && inlet.getTripCause() == TurbineCasingCapBlockEntity.TRIP_EXHAUST,
                    "with nowhere for the exhaust to go the hood fills and the line trips" + describe(inlet));
            helper.assertTrue(inlet.getRotorRpm() == 0.0F && turbineAt(helper, SMALL).getGeneratedSpeed() == 0.0F,
                    "and a tripped line stops" + describe(inlet));
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 600)
    public static void overpressureTripsTheLineUntilItFalls(GameTestHelper helper) {
        sealedLine(helper);
        ReinforcedTankBlockEntity supply = supply(helper, 13000.0D, 4000);
        condenser(helper);
        double[] pressure = { 13000.0D };
        helper.onEachTick(() -> {
            supply.setPressure(pressure[0]);
            supply.setTemperature(WaterPhysics.boilingPointKelvin(pressure[0]) + 5.0D);
            if (supply.vesselInventory().getSteamAmount() < 2000) {
                supply.vesselInventory().fillSteam(4000, FluidAction.EXECUTE);
            }
        });

        helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL * 2L + 5L, () -> {
            TurbineCasingCapBlockEntity inlet = capAt(helper, INLET);
            helper.assertTrue(inlet.isTripped() && inlet.getTripCause() == TurbineCasingCapBlockEntity.TRIP_INLET,
                    "steam past the line's rating should trip it" + describe(inlet));
            pressure[0] = 1000.0D;
            helper.runAfterDelay(HeatTuning.TURBINE_TRIP_TICKS + HeatTuning.TURBINE_SCAN_INTERVAL * 6L, () -> {
                helper.assertTrue(!inlet.isTripped() && inlet.getRotorRpm() > 0.0F,
                        "and it should run again once the pressure is down" + describe(inlet));
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 500)
    public static void shuttingTheValveRunsTheRotorDown(GameTestHelper helper) {
        sealedLine(helper);
        heldSupply(helper, 1000.0D);
        condenser(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        helper.runAfterDelay(150L, () -> {
            TurbineCasingCapBlockEntity inlet = capAt(helper, INLET);
            float running = inlet.getRotorRpm();
            helper.assertTrue(running > 0.0F, "the line should be up to speed first" + describe(inlet));
            for (int i = 0; i < 4; i++) {
                inlet.cycleValve(player);
            }
            helper.assertTrue(inlet.effectiveValve() == 0.0D, "four steps should shut the valve");
            helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL + 2L, () -> {
                helper.assertTrue(inlet.getFlowRate() == 0.0F, "a shut valve lets no steam in" + describe(inlet));
                helper.assertTrue(inlet.getRotorRpm() > 0.0F,
                        "but the rotor's weight keeps it turning for a moment" + describe(inlet));
                helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL * 20L, () -> {
                    helper.assertTrue(inlet.getRotorRpm() == 0.0F, "before it runs down" + describe(inlet));
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void redstoneOnTheCapsFaceSetsTheValve(GameTestHelper helper) {
        sealedLine(helper);
        heldSupply(helper, 1000.0D);
        condenser(helper);
        TurbineCasingCapBlockEntity inlet = capAt(helper, INLET);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 4; i++) {
            inlet.cycleValve(player);
        }
        helper.setBlock(new BlockPos(1, Y + 2, Z + 2), Blocks.REDSTONE_BLOCK.defaultBlockState());

        helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL * 3L, () -> {
            helper.assertTrue(inlet.effectiveValve() == 1.0D,
                    "a full signal should open the valve the hand had shut, reading " + inlet.effectiveValve());
            helper.assertTrue(inlet.getFlowRate() > 0.0F, "and let steam in" + describe(inlet));
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void anOpenLineRunsItsTurbinesOnTheirOwn(GameTestHelper helper) {
        sealedLine(helper);
        heldSupply(helper, 1000.0D);
        condenser(helper);

        helper.runAfterDelay(100L, () -> {
            SmallTurbineBlockEntity head = turbineAt(helper, SMALL);
            helper.assertTrue(head.isInLine(), "the turbines should be running as one line");
            helper.destroyBlock(EXHAUST);
            helper.runAfterDelay(HeatTuning.TURBINE_SCAN_INTERVAL + 2L, () -> {
                TurbineCasingCapBlockEntity inlet = capAt(helper, INLET);
                helper.assertTrue(inlet.getStatus() == TurbineLine.Status.OPEN_END,
                        "with its exhaust cap gone the line is open" + describe(inlet));
                helper.assertTrue(!head.isInLine() && !turbineAt(helper, SECOND).isInLine(),
                        "and its turbines go back to running alone");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void theLineSwallowsLikeARealTurbine(GameTestHelper helper) {
        double design = 266.0D;
        double kelvin = WaterPhysics.boilingPointKelvin(2000.0D);
        double at1 = TurbineCasingCapBlockEntity.swallowingCapacity(design, 1000.0D, kelvin, 5.0D);
        double at2 = TurbineCasingCapBlockEntity.swallowingCapacity(design, 2000.0D, kelvin, 5.0D);
        helper.assertTrue(Math.abs(at2 / at1 - 2.0D) < 0.01D,
                "flow should go with the inlet pressure, " + at1 + " then " + at2 + " mB/t");
        helper.assertTrue(TurbineCasingCapBlockEntity.swallowingCapacity(design, 1000.0D, kelvin, 1000.0D) == 0.0D,
                "with no pressure drop nothing flows");
        double choked = TurbineCasingCapBlockEntity.swallowingCapacity(design, 1000.0D, kelvin, 900.0D);
        helper.assertTrue(choked < at1 * 0.5D, "a high back pressure chokes the flow off, " + choked);
        double hotter = TurbineCasingCapBlockEntity.swallowingCapacity(design, 1000.0D, kelvin + 100.0D, 5.0D);
        helper.assertTrue(hotter < at1, "thinner superheated steam passes less mass");
        double rated = TurbineCasingCapBlockEntity.swallowingCapacity(design,
                HeatTuning.TURBINE_LINE_DESIGN_PRESSURE,
                WaterPhysics.boilingPointKelvin(HeatTuning.TURBINE_LINE_DESIGN_PRESSURE), 5.0D);
        helper.assertTrue(Math.abs(rated - design) < 0.5D, "at the design point it passes its rated flow, " + rated);
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 1600)
    public static void theSealedRigMakesStress(GameTestHelper helper) {
        BlockPos base = new BlockPos(8, 0, 2);
        BlockPos inletPos = TurbinePlantDemo.buildSealedAt(helper.getLevel(), helper.absolutePos(base),
                Direction.SOUTH, Direction.WEST, 3);

        helper.runAfterDelay(1300L, () -> {
            TurbineCasingCapBlockEntity inlet = (TurbineCasingCapBlockEntity) helper.getLevel()
                    .getBlockEntity(inletPos);
            helper.assertTrue(inlet != null && inlet.getStatus() == TurbineLine.Status.SEALED,
                    "the rig's line should be sealed" + (inlet == null ? "" : describe(inlet)));
            helper.assertTrue(!inlet.isTripped() && inlet.getRotorRpm() > 0.0F,
                    "three heated columns should run the line on their own pressure" + describe(inlet));
            helper.assertTrue(inlet.getStress() > 20000.0D,
                    "and make useful stress" + describe(inlet));
            helper.succeed();
        });
    }
}
