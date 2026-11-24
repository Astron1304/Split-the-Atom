package net.multyfora.sta.condenser;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.pipe.PipePressure;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.TurbineTuning;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class CondenserTest {

    private static final BlockPos MIN = new BlockPos(4, 2, 4);

    private static void build(GameTestHelper helper, int sizeX, int sizeY, int sizeZ) {
        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < sizeY; y++) {
                for (int z = 0; z < sizeZ; z++) {
                    helper.setBlock(MIN.offset(x, y, z), SplittheAtom.CONDENSER.get());
                }
            }
        }
    }

    private static void pumpCoolingWater(GameTestHelper helper, int sizeX, int mbPerTick) {
        helper.onEachTick(() -> {
            IFluidHandler in = handler(helper, MIN, Direction.WEST);
            IFluidHandler out = handler(helper, MIN.offset(sizeX - 1, 0, 0), Direction.EAST);
            CondenserBlockEntity head = at(helper, MIN);
            if (in != null && out != null && head != null && head.isFormed()) {
                out.drain(mbPerTick, FluidAction.EXECUTE);
                in.fill(new FluidStack(Fluids.WATER, mbPerTick), FluidAction.EXECUTE);
            }
        });
    }

    private static CondenserBlockEntity at(GameTestHelper helper, BlockPos relative) {
        return helper.getBlockEntity(relative) instanceof CondenserBlockEntity part ? part : null;
    }

    private static IFluidHandler handler(GameTestHelper helper, BlockPos relative, Direction side) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(relative), side);
    }

    @GameTest(template = "empty16x32x16")
    public static void dyePaintsTheWholeCondenser(GameTestHelper helper) {
        build(helper, 2, 1, 1);
        helper.runAfterDelay(5L, () -> {
            helper.assertTrue(helper.getBlockState(MIN).getValue(CondenserBlock.COLOR) == DyeColor.YELLOW,
                    "a condenser starts out yellow");
            helper.assertTrue(CondenserStructure.paint(helper.getLevel(), helper.absolutePos(MIN), DyeColor.BLUE),
                    "it takes a new colour");
            helper.setBlock(MIN.offset(2, 0, 0), SplittheAtom.CONDENSER.get());
            helper.runAfterDelay(5L, () -> {
                for (int x = 0; x < 3; x++) {
                    BlockState state = helper.getBlockState(MIN.offset(x, 0, 0));
                    helper.assertTrue(state.getValue(CondenserBlock.COLOR) == DyeColor.BLUE,
                            "every block is blue, the one added later too, block " + x + " reads " + state);
                }
                CondenserBlockEntity head = at(helper, MIN);
                helper.assertTrue(head != null && head.isFormed() && head.blocks() == 3,
                        "and it is still one condenser");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void oneBlockIsACondenser(GameTestHelper helper) {
        build(helper, 1, 1, 1);
        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity head = at(helper, MIN);
            helper.assertTrue(head != null && head.isFormed(), "a single block is a condenser by itself");
            helper.assertTrue(head.condenseRate() == CondenserTuning.CONDENSE_PER_BLOCK,
                    "condensing one block's share, " + head.condenseRate() + " mB/t");
            double vacuum = WaterPhysics.saturationPressureKPa(HeatTuning.AMBIENT_TEMPERATURE);
            helper.assertTrue(head.getPressure() <= vacuum + 1.0E-6D,
                    "an idle condenser sits at the vapour pressure of cold water, " + head.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void anyBoxUpToSixFormsOneCondenser(GameTestHelper helper) {
        build(helper, 6, 2, 3);
        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity far = at(helper, MIN.offset(5, 1, 2));
            helper.assertTrue(far != null && far.isFormed(), "a 6 x 2 x 3 box forms");
            CondenserBlockEntity head = far.controller();
            helper.assertTrue(head == at(helper, MIN) && head.blocks() == 36,
                    "as one condenser of 36 blocks, it counts " + head.blocks());
            helper.assertTrue(head.condenseRate() == 36 * CondenserTuning.CONDENSE_PER_BLOCK,
                    "each block condensing its share, " + head.condenseRate() + " mB/t");
            BlockState corner = helper.getBlockState(MIN);
            helper.assertTrue(corner.getValue(CondenserBlock.AXIS) == Direction.Axis.X,
                    "the tubes run the long way");
            helper.assertTrue(corner.getValue(CondenserBlock.joined(Direction.EAST))
                    && corner.getValue(CondenserBlock.joined(Direction.UP))
                    && corner.getValue(CondenserBlock.joined(Direction.SOUTH))
                    && !corner.getValue(CondenserBlock.joined(Direction.WEST))
                    && !corner.getValue(CondenserBlock.joined(Direction.DOWN))
                    && !corner.getValue(CondenserBlock.joined(Direction.NORTH)),
                    "and a corner block joins its three neighbours, it reads " + corner);
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void aWrenchTurnsASquareCondensersWaterboxes(GameTestHelper helper) {
        build(helper, 3, 2, 3);
        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity head = at(helper, MIN);
            helper.assertTrue(head != null && head.isFormed(), "a 3 x 2 x 3 box forms");
            helper.assertTrue(head.isWaterboxFace(Direction.WEST) && !head.isWaterboxFace(Direction.NORTH),
                    "a square box starts with its waterboxes east and west");
            BlockPos pos = helper.absolutePos(MIN);
            BlockState state = helper.getLevel().getBlockState(pos);
            ((CondenserBlock) state.getBlock()).onWrenched(state, new UseOnContext(helper.getLevel(), null,
                    InteractionHand.MAIN_HAND, ItemStack.EMPTY,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
            CondenserBlockEntity turned = at(helper, MIN);
            helper.assertTrue(turned.isWaterboxFace(Direction.NORTH) && !turned.isWaterboxFace(Direction.WEST),
                    "the wrench turns them to north and south");
            helper.assertTrue(helper.getBlockState(MIN).getValue(CondenserBlock.AXIS) == Direction.Axis.Z,
                    "and the box shows it");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void sevenLongIsTooBig(GameTestHelper helper) {
        build(helper, 7, 1, 1);
        helper.runAfterDelay(5L, () -> {
            helper.assertTrue(!at(helper, MIN).isFormed(), "seven in a row is one too many");
            helper.assertTrue(CondenserStructure.survey(helper.getLevel(), helper.absolutePos(MIN)).problem()
                    == CondenserStructure.Problem.TOO_BIG, "and reads too big");
            helper.setBlock(MIN.offset(6, 0, 0), Blocks.AIR);
            helper.runAfterDelay(5L, () -> {
                helper.assertTrue(at(helper, MIN).isFormed() && at(helper, MIN).blocks() == 6,
                    "six in a row forms");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void onlyAWholeBoxWorks(GameTestHelper helper) {
        build(helper, 3, 3, 3);
        helper.runAfterDelay(5L, () -> {
            helper.assertTrue(at(helper, MIN).isFormed(), "it forms whole");
            helper.setBlock(MIN.offset(2, 1, 1), Blocks.AIR);
            helper.runAfterDelay(5L, () -> {
                helper.assertTrue(!at(helper, MIN).isFormed(), "a missing block breaks the box");
                helper.assertTrue(CondenserStructure.survey(helper.getLevel(), helper.absolutePos(MIN)).problem()
                        == CondenserStructure.Problem.NOT_A_BOX, "and reads as not a box");
                helper.assertTrue(handler(helper, MIN, Direction.DOWN).fill(new FluidStack(StaFluids.STEAM.get(), 50),
                        FluidAction.EXECUTE) == 0, "a broken condenser takes no steam");
                helper.assertTrue(!helper.getBlockState(MIN).getValue(CondenserBlock.joined(Direction.UP)),
                        "and its blocks stand apart");
                helper.setBlock(MIN.offset(2, 1, 1), SplittheAtom.CONDENSER.get());
                helper.runAfterDelay(5L, () -> {
                    helper.assertTrue(at(helper, MIN).isFormed(), "putting the block back mends it");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void growingItKeepsWhatItHolds(GameTestHelper helper) {
        build(helper, 2, 1, 1);
        helper.runAfterDelay(5L, () -> {
            int filled = handler(helper, MIN, Direction.WEST).fill(new FluidStack(Fluids.WATER, 1000),
                    FluidAction.EXECUTE);
            helper.assertTrue(filled == 2 * CondenserTuning.COOLANT_PER_BLOCK,
                    "the tubes of two blocks take only what they hold, " + filled);
            helper.setBlock(MIN.offset(-1, 0, 0), SplittheAtom.CONDENSER.get());
            helper.runAfterDelay(5L, () -> {
                CondenserBlockEntity head = at(helper, MIN.offset(-1, 0, 0));
                helper.assertTrue(head.isController() && head.blocks() == 3, "a third block joins on");
                helper.assertTrue(head.getCoolant() == filled,
                        "and the water inside moves over to the bigger condenser, it holds " + head.getCoolant());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void steamGoesInTheShellAndCoolingWaterInTheWaterboxes(GameTestHelper helper) {
        build(helper, 3, 3, 3);
        pumpCoolingWater(helper, 3, 100);
        Direction[] shell = { Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH };
        helper.runAfterDelay(5L, () -> {
            for (Direction side : shell) {
                BlockPos face = MIN.offset(1 + side.getStepX(), 1 + side.getStepY(), 1 + side.getStepZ());
                IFluidHandler in = handler(helper, face, side);
                int taken = in.fill(new FluidStack(StaFluids.STEAM.get(), 30), FluidAction.EXECUTE);
                helper.assertTrue(taken == 30, "steam goes in through the " + side + " of the shell, took " + taken);
                helper.assertTrue(in.fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE) == 0,
                        "but water doesn't");
            }
            for (Direction end : new Direction[] { Direction.WEST, Direction.EAST }) {
                IFluidHandler box = handler(helper, MIN.offset(1 + end.getStepX(), 2, 1), end);
                helper.assertTrue(box.fill(new FluidStack(StaFluids.STEAM.get(), 30), FluidAction.EXECUTE) == 0,
                        "the " + end + " waterbox takes no steam");
                helper.assertTrue(box.getFluidInTank(0).is(Fluids.WATER), "it holds the cooling water");
            }
            IFluidHandler top = handler(helper, MIN.offset(0, 2, 1), Direction.UP);
            helper.assertTrue(top.fill(new FluidStack(StaFluids.STEAM.get(), 1), FluidAction.SIMULATE) == 1,
                    "the top of an end block is still shell");
            helper.runAfterDelay(40L, () -> {
                int got = 0;
                for (Direction side : shell) {
                    BlockPos face = MIN.offset(1 + side.getStepX(), 1 + side.getStepY(), 1 + side.getStepZ());
                    FluidStack water = handler(helper, face, side).drain(30, FluidAction.EXECUTE);
                    helper.assertTrue(water.is(Fluids.WATER) && water.getAmount() == 30,
                            "condensate comes out of the " + side + " of the shell, got " + water.getAmount());
                    got += water.getAmount();
                }
                helper.assertTrue(got == 120 && at(helper, MIN).getWater() == 0 && at(helper, MIN).getSteam() == 0,
                        "all 120 mB of steam came back as water, got " + got);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void itNeitherPullsSteamNorPushesWater(GameTestHelper helper) {
        build(helper, 3, 3, 3);
        pumpCoolingWater(helper, 3, 100);
        BlockPos boiler = MIN.offset(1, 3, 1);
        BlockPos catcher = MIN.offset(1, -1, 1);
        helper.setBlock(boiler, SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(catcher, SplittheAtom.REINFORCED_TANK.get());
        helper.runAfterDelay(5L, () -> {
            ReinforcedTankBlockEntity source = (ReinforcedTankBlockEntity) helper.getBlockEntity(boiler);
            source.vesselInventory().fill(new FluidStack(StaFluids.STEAM.get(), 500), FluidAction.EXECUTE);
            at(helper, MIN).receiveSteam(100);
            helper.runAfterDelay(60L, () -> {
                ReinforcedTankBlockEntity sink = (ReinforcedTankBlockEntity) helper.getBlockEntity(catcher);
                int held = source.vessel().vesselInventory().getTotalAmount();
                helper.assertTrue(held == 500, "steam sitting in a tank on top stays there, it holds " + held);
                helper.assertTrue(sink.vessel().vesselInventory().getFluidAmount() == 0,
                        "and the water waits in the hotwell rather than being pushed into the tank under it");
                helper.assertTrue(at(helper, MIN).getWater() == 100,
                        "the hotwell holds what was condensed, " + at(helper, MIN).getWater() + " mB");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void withoutCoolingWaterNothingCondenses(GameTestHelper helper) {
        build(helper, 3, 3, 3);
        helper.onEachTick(() -> {
            CondenserBlockEntity head = at(helper, MIN);
            if (head != null && head.isFormed()) {
                head.receiveSteam(100);
            }
        });
        helper.runAfterDelay(40L, () -> {
            CondenserBlockEntity head = at(helper, MIN);
            helper.assertTrue(head.getWater() == 0 && head.getSteam() > 0,
                    "with dry tubes the steam has nothing to give its heat to, it condensed " + head.getWater());
            helper.assertTrue(head.getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "so it backs up and there is no vacuum, " + head.getPressure() + " kPa");
            int filled = handler(helper, MIN, Direction.WEST).fill(new FluidStack(Fluids.WATER, 10000),
                    FluidAction.EXECUTE);
            helper.assertTrue(filled == head.coolantCapacity(), "the tubes take only what they hold, " + filled);
            helper.runAfterDelay(160L, () -> {
                helper.assertTrue(head.getWater() > 0, "water in the tubes starts it condensing");
                helper.assertTrue(head.getCoolantTemperature() > CondenserTuning.COOLANT_SUPPLY_TEMPERATURE + 50.0D,
                        "but still water warms up towards the steam, " + head.getCoolantTemperature() + " K");
                helper.assertTrue(head.getCondensed() < 100,
                        "until it can't keep up with the steam coming in, condensing " + head.getCondensed());
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400)
    public static void theHarderItWorksTheWorseTheVacuum(GameTestHelper helper) {
        build(helper, 3, 3, 3);
        pumpCoolingWater(helper, 3, 600);
        int[] steam = { 100 };
        helper.onEachTick(() -> {
            CondenserBlockEntity head = at(helper, MIN);
            if (head != null && head.isFormed()) {
                head.receiveSteam(steam[0]);
                handler(helper, MIN, Direction.DOWN).drain(10000, FluidAction.EXECUTE);
            }
        });
        helper.runAfterDelay(150L, () -> {
            CondenserBlockEntity head = at(helper, MIN);
            double light = head.getPressure();
            helper.assertTrue(head.getCondensed() == 100, "100 mB/t all condenses in 27 blocks, "
                    + head.getCondensed());
            helper.assertTrue(light > WaterPhysics.saturationPressureKPa(HeatTuning.AMBIENT_TEMPERATURE)
                    && light < 10.0D, "well inside its rating it holds a deep vacuum, " + light + " kPa");
            helper.assertTrue(head.getCoolantOutletTemperature() > CondenserTuning.COOLANT_SUPPLY_TEMPERATURE + 0.5D,
                    "and the cooling water leaves warmer than it came, " + head.getCoolantOutletTemperature());
            steam[0] = 800;
            helper.runAfterDelay(150L, () -> {
                helper.assertTrue(head.getCondensed() > 700,
                        "pushed to three times its rating it still condenses, " + head.getCondensed());
                helper.assertTrue(head.getPressure() > 3.0D * light,
                        "but hot, at a much poorer vacuum, " + head.getPressure() + " kPa against " + light);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 800)
    public static void aFullHotwellBacksTheSteamUp(GameTestHelper helper) {
        build(helper, 1, 1, 1);
        pumpCoolingWater(helper, 1, 100);
        helper.onEachTick(() -> {
            CondenserBlockEntity head = at(helper, MIN);
            if (head != null && head.isFormed()) {
                head.receiveSteam(8);
            }
        });
        helper.runAfterDelay(600L, () -> {
            CondenserBlockEntity head = at(helper, MIN);
            helper.assertTrue(head.getWater() == head.hotwellCapacity(),
                    "with nothing drawing water off the hotwell fills, " + head.getWater() + " of "
                            + head.hotwellCapacity());
            helper.assertTrue(head.getCondensed() == 0, "and once it's full it stops condensing");
            helper.assertTrue(head.getPressure() > HeatTuning.AMBIENT_PRESSURE,
                    "so the steam backs up and the vacuum is lost, " + head.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void turbinesSeeItsVacuumThroughThePipes(GameTestHelper helper) {
        build(helper, 3, 3, 3);
        BlockPos pipe = MIN.offset(1, 3, 1);
        helper.setBlock(pipe, SplittheAtom.REINFORCED_FLUID_PIPE.get());
        helper.setBlock(pipe.above(), SplittheAtom.REINFORCED_FLUID_PIPE.get());
        helper.runAfterDelay(5L, () -> {
            PipePressure.Reading reading = PipePressure.nearestExhaust(helper.getLevel(),
                    helper.absolutePos(pipe.above()), TurbineTuning.PORT_SCAN_BUDGET);
            helper.assertTrue(reading.foundVessel(), "a pipe run off any face leads to the condenser");
            helper.assertTrue(reading.pressure() < 10.0D,
                    "and an exhaust there sees its vacuum, " + reading.pressure() + " kPa");
            helper.assertTrue(PipePressure.sinkAt(helper.getLevel(), helper.absolutePos(MIN.offset(1, 2, 1)))
                    .receiveSteam(80) == 80, "exhaust sent down the pipe goes in");
            helper.assertTrue(!PipePressure.nearest(helper.getLevel(), helper.absolutePos(pipe.above()),
                    TurbineTuning.PORT_SCAN_BUDGET).foundVessel(),
                    "but a condenser is no source of steam for a turbine's inlet");
            helper.succeed();
        });
    }
}
