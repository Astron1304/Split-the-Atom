package net.multyfora.sta.generator;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.cable.CableConnectorBlock;
import net.multyfora.sta.cable.CableShape;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class GeneratorTest {

    private static final String PLOT = "empty16x32x16";

    private static BlockState block(Axis axis) {
        return SplittheAtom.ELECTRIC_GENERATOR.get().defaultBlockState().setValue(GeneratorBlock.HORIZONTAL_AXIS, axis);
    }

    private static void fill(GameTestHelper helper, BlockPos from, int length, int width) {
        for (int x = 0; x < length; x++) {
            for (int y = 0; y < width; y++) {
                for (int z = 0; z < width; z++) {
                    helper.setBlock(from.offset(x, y, z), block(axisOfLength(helper)));
                }
            }
        }
    }

    private static Axis axisOfLength(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        BlockPos along = helper.absolutePos(new BlockPos(1, 0, 0));
        return along.getX() != origin.getX() ? Axis.X : Axis.Z;
    }

    private static GeneratorBlockEntity at(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(relative)) instanceof GeneratorBlockEntity be ? be
                : null;
    }

    private static void motor(GameTestHelper helper, BlockPos relative, Direction towards, int rpm) {
        Direction facing = helper.getTestRotation().rotate(towards);
        helper.setBlock(relative, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING,
                facing));
        ((CreativeMotorBlockEntity) helper.getBlockEntity(relative)).generatedSpeed.setValue(rpm);
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void aLoneBlockIsASmallGenerator(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        fill(helper, pos, 1, 1);
        helper.runAfterDelay(5, () -> {
            BlockState state = helper.getBlockState(pos);
            helper.assertTrue(state.getValue(GeneratorBlock.CORE) == GeneratorCore.SMALL, "core " + state);
            helper.assertTrue(state.getValue(GeneratorBlock.SEGMENT) == GeneratorSegment.SINGLE, "segment " + state);
            helper.assertTrue(at(helper, pos).isDriver(), "it drives itself");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void nineBlocksALayerMakeAThreeByThree(GameTestHelper helper) {
        BlockPos from = new BlockPos(3, 2, 3);
        fill(helper, from, 4, 3);
        helper.runAfterDelay(5, () -> {
            int cores = 0;
            GeneratorBlockEntity driver = null;
            for (int x = 0; x < 4; x++) {
                for (int y = 0; y < 3; y++) {
                    for (int z = 0; z < 3; z++) {
                        BlockPos pos = from.offset(x, y, z);
                        GeneratorBlockEntity be = at(helper, pos);
                        helper.assertTrue(be != null && be.getWidth() == 3 && be.getHeight() == 4,
                                "part " + pos + " is " + (be == null ? "missing" : be.getWidth() + "x" + be.getHeight()));
                        GeneratorCore core = helper.getBlockState(pos).getValue(GeneratorBlock.CORE);
                        if (core != GeneratorCore.NONE) {
                            cores++;
                            helper.assertTrue(core == GeneratorCore.MEDIUM && y == 1 && z == 1, "core at " + pos);
                        }
                        if (be.isDriver()) {
                            helper.assertTrue(driver == null, "one driver only");
                            driver = be;
                        }
                    }
                }
            }
            helper.assertTrue(cores == 4, "four core blocks, found " + cores);
            helper.assertTrue(driver != null && driver.blocks() == 36, "the driver knows its size");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void evenSquaresStaySeparate(GameTestHelper helper) {
        BlockPos from = new BlockPos(3, 2, 3);
        fill(helper, from, 1, 2);
        helper.runAfterDelay(5, () -> {
            for (int y = 0; y < 2; y++) {
                for (int z = 0; z < 2; z++) {
                    GeneratorBlockEntity be = at(helper, from.offset(0, y, z));
                    helper.assertTrue(be.getWidth() == 1 && be.isController(), "each is its own 1x1");
                    helper.assertTrue(helper.getBlockState(from.offset(0, y, z)).getValue(GeneratorBlock.CORE)
                            == GeneratorCore.SMALL, "and a small core");
                }
            }
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void breakingABlockSplitsIt(GameTestHelper helper) {
        BlockPos from = new BlockPos(3, 2, 3);
        fill(helper, from, 1, 3);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(at(helper, from.offset(0, 1, 1)).getWidth() == 3, "formed");
            helper.setBlock(from, Blocks.AIR.defaultBlockState());
        });
        helper.runAfterDelay(15, () -> {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 3; z++) {
                    if (y == 0 && z == 0) {
                        continue;
                    }
                    BlockPos pos = from.offset(0, y, z);
                    helper.assertTrue(at(helper, pos).getWidth() == 1, "split at " + pos);
                    helper.assertTrue(helper.getBlockState(pos).getValue(GeneratorBlock.CORE) == GeneratorCore.SMALL,
                            "small core at " + pos + ": " + helper.getBlockState(pos));
                }
            }
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 200)
    public static void aTurnedShaftMakesEnergyWithoutOverstress(GameTestHelper helper) {
        BlockPos from = new BlockPos(4, 2, 4);
        fill(helper, from, 2, 1);
        motor(helper, from.offset(-1, 0, 0), Direction.EAST, 64);
        helper.runAfterDelay(60, () -> {
            GeneratorBlockEntity driver = at(helper, from);
            helper.assertTrue(driver.isDriver() && driver.blocks() == 2, "driver of two blocks");
            helper.assertTrue(driver.getTheoreticalSpeed() != 0.0F, "it turns");
            helper.assertTrue(!driver.isOverStressed(), "not overstressed");
            helper.assertTrue(driver.loadSU() > 0.0F && driver.loadSU() <= driver.ratedSU(),
                    "load " + driver.loadSU() + " of " + driver.ratedSU());
            helper.assertTrue(driver.energy() > 0, "energy " + driver.energy());
            helper.assertTrue(!driver.energyAccess().canReceive(), "a driven generator takes no energy");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 300)
    public static void aFullGeneratorLetsGoOfTheShaft(GameTestHelper helper) {
        BlockPos from = new BlockPos(4, 2, 4);
        fill(helper, from, 1, 1);
        motor(helper, from.offset(-1, 0, 0), Direction.EAST, 64);
        helper.runAfterDelay(200, () -> {
            GeneratorBlockEntity driver = at(helper, from);
            helper.assertTrue(driver.energy() >= driver.energyCapacity() * GeneratorTuning.FILL_HIGH - 64,
                    "nearly full: " + driver.energy() + " of " + driver.energyCapacity());
            helper.assertTrue(driver.loadSU() < driver.ratedSU() * 0.1D, "load fell to " + driver.loadSU());
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 200)
    public static void twoGeneratorsShareWhatASmallSourceCanGive(GameTestHelper helper) {
        BlockPos first = new BlockPos(4, 2, 4);
        fill(helper, first, 1, 1);
        BlockPos shaft = first.offset(1, 0, 0);
        helper.setBlock(shaft, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, axisOfLength(helper)));
        BlockPos second = first.offset(2, 0, 0);
        fill(helper, second, 3, 1);
        BlockPos wheel = first.offset(-1, 0, 0);
        motor(helper, wheel, Direction.EAST, 16);
        helper.runAfterDelay(60, () -> {
            GeneratorBlockEntity a = at(helper, first);
            GeneratorBlockEntity b = at(helper, second);
            KineticBlockEntity link = (KineticBlockEntity) helper.getBlockEntity(shaft);
            helper.assertTrue(!link.isOverStressed(), "never overstressed");
            helper.assertTrue(a.loadSU() > 0.0F && b.loadSU() > 0.0F, "both load: " + a.loadSU() + ", " + b.loadSU());
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 300)
    public static void fedEnergyItTurnsItsShaft(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        fill(helper, pos, 1, 1);
        BlockPos shaft = pos.offset(1, 0, 0);
        helper.setBlock(shaft, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, axisOfLength(helper)));
        helper.runAfterDelay(1, () -> at(helper, pos).setSetting(GeneratorTuning.DEFAULT_MOTOR_RPM));
        helper.onEachTick(() -> {
            IEnergyStorage storage = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                    helper.absolutePos(pos), Direction.UP);
            if (storage != null) {
                storage.receiveEnergy(100_000, false);
            }
        });
        helper.runAfterDelay(120, () -> {
            GeneratorBlockEntity driver = at(helper, pos);
            helper.assertTrue(driver.isMotor(), "it runs as a motor");
            KineticBlockEntity link = (KineticBlockEntity) helper.getBlockEntity(shaft);
            helper.assertTrue(Math.abs(link.getSpeed()) == GeneratorTuning.DEFAULT_MOTOR_RPM,
                    "the shaft turns at " + link.getSpeed());
            helper.assertTrue(!driver.energyAccess().canExtract(), "a motor gives no energy back");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 300)
    public static void aMotorStopsWhenItsEnergyRunsOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        fill(helper, pos, 1, 1);
        helper.runAfterDelay(5, () -> {
            at(helper, pos).setSetting(GeneratorTuning.DEFAULT_MOTOR_RPM);
            IEnergyStorage storage = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                    helper.absolutePos(pos), Direction.UP);
            helper.assertTrue(storage != null && storage.receiveEnergy(100_000, false) > 0, "it takes energy");
            at(helper, pos).setEnergy(at(helper, pos).energyCapacity() / 3);
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(at(helper, pos).isMotor(), "it started");
            at(helper, pos).setEnergy(1000);
        });
        helper.runAfterDelay(280, () -> {
            GeneratorBlockEntity driver = at(helper, pos);
            helper.assertTrue(!driver.isMotor() && driver.getTheoreticalSpeed() == 0.0F, "it stopped");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 500)
    public static void aRoundTripGivesBackLessStressThanItTook(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos first = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos second = first.south(4);
        BlockState generator = block(Axis.X);
        level.setBlock(first, generator, 3);
        level.setBlock(first.west(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING,
                Direction.EAST), 3);
        ((CreativeMotorBlockEntity) level.getBlockEntity(first.west())).generatedSpeed.setValue(64);
        level.setBlock(second, generator, 3);
        level.setBlock(second.east(), AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Axis.X), 3);
        level.setBlock(second.east(2), generator, 3);
        level.setBlock(first.south(), SplittheAtom.CABLE_CONNECTOR.get().defaultBlockState()
                .setValue(CableConnectorBlock.FACING, Direction.NORTH), 3);
        level.setBlock(second.north(), SplittheAtom.CABLE_CONNECTOR.get().defaultBlockState()
                .setValue(CableConnectorBlock.FACING, Direction.SOUTH), 3);
        level.setBlock(first.south(2), SplittheAtom.CABLE.get().defaultBlockState(), 3);
        CableShape.relay(level, first.south(2), Direction.NORTH);
        helper.runAfterDelay(5, () -> ((GeneratorBlockEntity) level.getBlockEntity(second))
                .setSetting(GeneratorTuning.DEFAULT_MOTOR_RPM));
        helper.runAfterDelay(450, () -> {
            GeneratorBlockEntity taking = (GeneratorBlockEntity) level.getBlockEntity(first);
            GeneratorBlockEntity giving = (GeneratorBlockEntity) level.getBlockEntity(second);
            helper.assertTrue(giving.isMotor(), "the second one runs as a motor");
            float in = taking.loadSU();
            float out = giving.getOrCreateNetwork().calculateCapacity();
            helper.assertTrue(in > 0.0F && out > in * 0.5F && out < in * 0.8F, "took " + in + " SU, gives " + out);
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 200)
    public static void anAlternatorNeverMotorsAndASpeedNeverGenerates(GameTestHelper helper) {
        BlockPos alternator = new BlockPos(4, 2, 4);
        BlockPos motor = new BlockPos(4, 2, 9);
        fill(helper, alternator, 1, 1);
        fill(helper, motor, 1, 1);
        motor(helper, motor.offset(-1, 0, 0), Direction.EAST, 64);
        helper.runAfterDelay(5, () -> {
            at(helper, alternator).setEnergy(at(helper, alternator).energyCapacity());
            at(helper, motor).setSetting(GeneratorTuning.DEFAULT_MOTOR_RPM);
        });
        int[] before = new int[1];
        helper.runAfterDelay(40, () -> before[0] = at(helper, motor).energy());
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(!at(helper, alternator).isMotor(), "a full alternator does not turn its shaft");
            GeneratorBlockEntity set = at(helper, motor);
            KineticBlockEntity wheel = (KineticBlockEntity) helper.getBlockEntity(motor.offset(-1, 0, 0));
            helper.assertTrue(set.energy() == before[0] && set.loadSU() == 0.0F,
                    "a generator set to a speed makes nothing from a turning shaft: " + before[0] + " -> "
                            + set.energy() + ", load " + set.loadSU());
            helper.assertTrue(wheel.getOrCreateNetwork().calculateStress() == 0.0F,
                    "and puts no stress on it: " + wheel.getOrCreateNetwork().calculateStress());
            IEnergyStorage in = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                    helper.absolutePos(alternator), Direction.UP);
            helper.assertTrue(in.receiveEnergy(100, true) == 0, "an alternator takes no FE");
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 200)
    public static void resistanceSetsHowMuchStressAnAlternatorTakes(GameTestHelper helper) {
        BlockPos full = new BlockPos(4, 2, 4);
        BlockPos half = new BlockPos(4, 2, 9);
        fill(helper, full, 1, 1);
        fill(helper, half, 1, 1);
        motor(helper, full.offset(-1, 0, 0), Direction.EAST, 64);
        motor(helper, half.offset(-1, 0, 0), Direction.EAST, 64);
        helper.runAfterDelay(2, () -> at(helper, half).setSetting(GeneratorDial.alternatorValue(GeneratorDial.MAX / 2)));
        helper.onEachTick(() -> {
            for (BlockPos pos : new BlockPos[] {full, half}) {
                if (at(helper, pos) != null) {
                    at(helper, pos).setEnergy(0);
                }
            }
        });
        helper.runAfterDelay(60, () -> {
            GeneratorBlockEntity a = at(helper, full);
            GeneratorBlockEntity b = at(helper, half);
            helper.assertTrue(Math.abs(a.loadSU() - a.ratedSU()) < 1.0D, "full resistance takes " + a.loadSU());
            helper.assertTrue(Math.abs(b.loadSU() - b.ratedSU() / 2.0D) < 1.0D, "half takes " + b.loadSU());
            helper.assertTrue(b.rateFE() < a.rateFE() * 0.6F, "and makes less FE: " + b.rateFE() + " vs " + a.rateFE());
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 700)
    public static void aSteadyFeedTurnsASteadyShaft(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        fill(helper, pos, 1, 1);
        BlockPos shaft = pos.offset(1, 0, 0);
        helper.setBlock(shaft, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, axisOfLength(helper)));
        helper.runAfterDelay(1, () -> at(helper, pos).setSetting(GeneratorTuning.DEFAULT_MOTOR_RPM));
        int[] changes = new int[1];
        float[] last = {-1.0F, Float.MAX_VALUE, 0.0F};
        helper.onEachTick(() -> {
            IEnergyStorage storage = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                    helper.absolutePos(pos), Direction.UP);
            if (storage != null) {
                storage.receiveEnergy(250, false);
            }
            KineticBlockEntity link = (KineticBlockEntity) helper.getBlockEntity(shaft);
            if (helper.getTick() >= 400 && link.hasNetwork()) {
                float capacity = link.getOrCreateNetwork().calculateCapacity();
                if (last[0] >= 0.0F && capacity != last[0]) {
                    changes[0]++;
                }
                last[0] = capacity;
                last[1] = Math.min(last[1], capacity);
                last[2] = Math.max(last[2], capacity);
            }
        });
        helper.runAfterDelay(650, () -> {
            GeneratorBlockEntity driver = at(helper, pos);
            helper.assertTrue(driver.isMotor(), "it runs as a motor");
            double expected = 250.0D * driver.size().efficiency() / GeneratorTuning.FE_PER_SU;
            helper.assertTrue(changes[0] == 0, "the offered stress changed " + changes[0] + " times between "
                    + last[1] + " and " + last[2] + " SU");
            helper.assertTrue(Math.abs(last[0] - expected) < driver.ratedSU() * 0.02D,
                    "it offers " + last[0] + " SU for " + expected + " SU worth of FE");
            helper.succeed();
        });
    }
}
