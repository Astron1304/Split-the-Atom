package net.multyfora.sta.reactor;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fuel.FuelGrappleBlock;
import net.multyfora.sta.fuel.FuelRodBlock;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.instrument.Alarm;
import net.multyfora.sta.instrument.Channel;
import net.multyfora.sta.instrument.LidPermit;
import net.multyfora.sta.instrument.SystemKind;
import net.multyfora.sta.instrument.SystemReading;
import net.multyfora.sta.vat.SteelVatBlock;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonHeadBlock;
import com.simibubi.create.content.contraptions.pulley.PulleyContraption;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.HorizontalAxisKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class RefuellingTest {

    private static final BlockPos CENTER = new BlockPos(7, 2, 7);
    private static final int RADIUS = 1;
    private static final int LID = 4;
    private static final int STROKE = 3;
    private static final BlockPos DRIVEN = new BlockPos(1, 0, 0);
    private static final BlockPos EMPTY = new BlockPos(-1, 0, 0);
    private static final BlockPos RING = new BlockPos(0, 0, -2);

    @GameTest(template = "empty16x32x16")
    public static void theLidLiftsAsOnePieceWithItsDrivesAndLeavesTheRodsIn(GameTestHelper helper) {
        build(helper);
        pistonDrive(helper);
        helper.runAfterDelay(5L, () -> {
            Contraption lift = search(helper, lid(RING));
            assertWholeLid(helper, lift);
            StructureBlockInfo guide = captured(helper, lift, lid(DRIVEN));
            helper.assertTrue(guide != null && ControlRodGuideBlock.holdsRod(guide.state()),
                    "the guide should come up as a guide still holding its rod, got " + guide);
            for (int y = 1; y <= STROKE; y++) {
                helper.assertTrue(captured(helper, lift, lid(DRIVEN).above(y)) != null,
                        "the rod " + y + " above the lid should ride up with it");
            }
            BlockPos piston = lid(DRIVEN).above(STROKE + 1);
            helper.assertTrue(captured(helper, lift, piston) != null, "and so should the drive piston");
            helper.assertTrue(captured(helper, lift, lid(DRIVEN).below()) == null,
                    "but the rod inside the core has to stay where it is");
            helper.assertTrue(captured(helper, lift, CENTER.above(1)) == null, "and so does the fuel");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void aDriveStillPullsItsRodsThroughTheLid(GameTestHelper helper) {
        build(helper);
        pistonDrive(helper);
        helper.runAfterDelay(5L, () -> {
            Contraption pull = search(helper, lid(DRIVEN).above(STROKE));
            StructureBlockInfo guide = captured(helper, pull, lid(DRIVEN));
            helper.assertTrue(guide != null && guide.state().getBlock() instanceof ControlRodBlock,
                    "a drive pulling its rods should take the rod out of the guide, not the guide, got " + guide);
            helper.assertTrue(captured(helper, pull, lid(DRIVEN).below()) != null,
                    "and the rod below the lid comes with it");
            for (int dx = -RADIUS - 1; dx <= RADIUS + 1; dx++) {
                for (int dz = -RADIUS - 1; dz <= RADIUS + 1; dz++) {
                    BlockPos at = lid(new BlockPos(dx, 0, dz));
                    StructureBlockInfo info = captured(helper, pull, at);
                    helper.assertTrue(info == null || !(info.state().getBlock() instanceof SteelVatBlock),
                            "the drive must not drag the lid along, it took " + at);
                }
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void aRopePulleyDriveRidesTheLidToo(GameTestHelper helper) {
        build(helper);
        helper.setBlock(lid(DRIVEN), ControlRodGuideBlock.rodPlaced(
                SplittheAtom.CONTROL_ROD_GUIDE.get().defaultBlockState()));
        helper.setBlock(lid(DRIVEN).below(), SplittheAtom.CONTROL_ROD.get());
        helper.setBlock(lid(DRIVEN).above(), SplittheAtom.CONTROL_ROD.get());
        helper.setBlock(lid(DRIVEN).above(2), AllBlocks.PULLEY_MAGNET.getDefaultState());
        helper.setBlock(lid(DRIVEN).above(3), AllBlocks.ROPE.getDefaultState());
        helper.setBlock(lid(DRIVEN).above(4), AllBlocks.ROPE_PULLEY.getDefaultState()
                .setValue(HorizontalAxisKineticBlock.HORIZONTAL_AXIS, Direction.Axis.X));
        helper.runAfterDelay(5L, () -> {
            Contraption lift = search(helper, lid(RING));
            assertWholeLid(helper, lift);
            for (int y = 1; y <= 4; y++) {
                helper.assertTrue(captured(helper, lift, lid(DRIVEN).above(y)) != null,
                        "the rope drive part " + y + " above the lid should ride up with it");
            }
            helper.assertTrue(captured(helper, lift, lid(DRIVEN).below()) == null, "the core rod stays put");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void grabbingAnEmptyGuideLeavesTheLidAlone(GameTestHelper helper) {
        build(helper);
        pistonDrive(helper);
        helper.runAfterDelay(5L, () -> {
            PulleyContraption grab = new PulleyContraption(0);
            try {
                grab.assemble(helper.getLevel(), helper.absolutePos(lid(EMPTY)));
            } catch (AssemblyException e) {
                helper.succeed();
                return;
            }
            assertLidStays(helper, grab);
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void aFullyLoweredRopePulleyRaisesOnlyItsRods(GameTestHelper helper) {
        build(helper);
        helper.setBlock(lid(DRIVEN), ControlRodGuideBlock.rodPlaced(
                SplittheAtom.CONTROL_ROD_GUIDE.get().defaultBlockState()));
        helper.setBlock(lid(DRIVEN).below(), SplittheAtom.CONTROL_ROD.get());
        helper.setBlock(lid(DRIVEN).above(), AllBlocks.PULLEY_MAGNET.getDefaultState());
        helper.setBlock(lid(DRIVEN).above(2), AllBlocks.ROPE.getDefaultState());
        helper.setBlock(lid(DRIVEN).above(3), AllBlocks.ROPE_PULLEY.getDefaultState()
                .setValue(HorizontalAxisKineticBlock.HORIZONTAL_AXIS, Direction.Axis.X));
        helper.runAfterDelay(5L, () -> {
            Contraption pull = search(helper, lid(DRIVEN));
            StructureBlockInfo guide = captured(helper, pull, lid(DRIVEN));
            helper.assertTrue(guide != null && guide.state().getBlock() instanceof ControlRodBlock,
                    "the pulley should draw the rod out of the guide, not the guide, got " + guide);
            helper.assertTrue(captured(helper, pull, lid(DRIVEN).below()) != null,
                    "and the rod below the lid comes with it");
            assertLidStays(helper, pull);
            helper.succeed();
        });
    }

    private static void assertLidStays(GameTestHelper helper, Contraption contraption) {
        for (int dx = -RADIUS - 1; dx <= RADIUS + 1; dx++) {
            for (int dz = -RADIUS - 1; dz <= RADIUS + 1; dz++) {
                BlockPos at = lid(new BlockPos(dx, 0, dz));
                StructureBlockInfo info = captured(helper, contraption, at);
                helper.assertTrue(info == null || !(info.state().getBlock() instanceof SteelVatBlock),
                        "the lid must stay on, but " + at + " came along");
            }
        }
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void liftingTheLidOpensTheVatAndSettingItBackSealsIt(GameTestHelper helper) {
        build(helper);
        pistonDrive(helper);
        int[] water = { 0 };
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            helper.assertTrue(vat != null && vat.isSealed(), "the vat should start sealed");
            vat.getTank().fill(new FluidStack(Fluids.WATER, 5 * FluidTankBlockEntity.getCapacityMultiplier()),
                    FluidAction.EXECUTE);
            water[0] = vat.getTank().getFluidAmount();
            move(helper, search(helper, lid(RING)), 3);
        });
        helper.runAfterDelay(30L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            helper.assertTrue(vat != null && vat.isFormed() && !vat.isSealed(),
                    "with the lid off the vat should stay formed but open");
            helper.assertTrue(vat.getTank().getFluidAmount() == water[0],
                    "and keep its water, " + water[0] + " went in, " + vat.getTank().getFluidAmount() + " is left");
            helper.assertBlockPresent(SplittheAtom.CONTROL_ROD.get(), lid(DRIVEN).below());
            helper.assertBlockPresent(SplittheAtom.CONTROL_ROD_GUIDE.get(), lid(DRIVEN).above(3));
            move(helper, search(helper, lid(RING).above(3)), -3);
        });
        helper.runAfterDelay(60L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            helper.assertTrue(vat != null && vat.isSealed(), "set back down, the lid should seal the vat again");
            helper.assertTrue(ControlRodGuideBlock.holdsRod(helper.getBlockState(lid(DRIVEN))),
                    "with the guide back over its rods");
            helper.assertTrue(vat.getTank().getFluidAmount() == water[0], "and the water still in");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void liftingAPressurisedLidBlowsTheVatDown(GameTestHelper helper) {
        build(helper);
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.getTank().fill(new FluidStack(Fluids.WATER, 5 * FluidTankBlockEntity.getCapacityMultiplier()),
                    FluidAction.EXECUTE);
            vat.charge(2000.0D);
            helper.assertTrue(vat.getPressure() > 1500.0D, "the vat should hold its charge, it is at "
                    + vat.getPressure());
            move(helper, search(helper, lid(RING)), 3);
        });
        helper.runAfterDelay(20L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            helper.assertTrue(vat != null && !vat.isSealed(), "the lid should be off");
            helper.assertTrue(vat.getPressure() < HeatTuning.AMBIENT_PRESSURE + 1.0D,
                    "and the vat should have blown down at once, it is at " + vat.getPressure() + " kPa");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void aGrappleLatchesOntoAColumnAndLetsGoWhenItIsSetDown(GameTestHelper helper) {
        BlockPos floor = new BlockPos(3, 1, 3);
        helper.setBlock(floor, Blocks.STONE);
        for (int y = 1; y <= 3; y++) {
            helper.setBlock(floor.above(y), SplittheAtom.FUEL_ROD.get());
        }
        BlockPos grapple = floor.above(4);
        helper.setBlock(grapple, SplittheAtom.FUEL_GRAPPLE.get());
        helper.runAfterDelay(2L, () -> {
            Contraption alone = search(helper, grapple);
            helper.assertTrue(alone.getBlocks().size() == 1, "a free grapple lifts only itself, it took "
                    + alone.getBlocks().size());
            move(helper, alone, 0);
        });
        helper.runAfterDelay(6L, () -> {
            helper.assertTrue(latched(helper, grapple), "set down on a fuel rod, the grapple should latch");
            Contraption column = search(helper, grapple);
            helper.assertTrue(column.getBlocks().size() == 4, "latched, it should take the whole column, it took "
                    + column.getBlocks().size());
            move(helper, column, 5);
        });
        helper.runAfterDelay(10L, () -> {
            helper.assertTrue(latched(helper, grapple.above(5)), "stopped in mid air it has to keep hold");
            helper.assertBlockPresent(SplittheAtom.FUEL_ROD.get(), floor.above(6));
            move(helper, search(helper, grapple.above(5)), -5);
        });
        helper.runAfterDelay(14L, () -> {
            helper.assertTrue(!latched(helper, grapple), "set down on the floor again, it should let go");
            helper.assertTrue(search(helper, grapple).getBlocks().size() == 1, "and lift only itself");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16")
    public static void theLidMonitorOnlyCallsItSafeWhenEveryCheckPasses(GameTestHelper helper) {
        SystemReading safe = LidPermit.of(reactor(100.0D, 0.0D, HeatTuning.AMBIENT_PRESSURE, 40.0D, 0.0D));
        helper.assertTrue(safe != null && safe.kind() == SystemKind.REACTOR_LID, "a reactor reading should map");
        helper.assertTrue(safe.active(Alarm.LID_SAFE) && !safe.anyFault(),
                "rods in, drained, depressurised, cool and no hydrogen is safe");
        check(helper, reactor(80.0D, 0.0D, HeatTuning.AMBIENT_PRESSURE, 40.0D, 0.0D), Alarm.LID_RODS_OUT);
        check(helper, reactor(100.0D, 30.0D, HeatTuning.AMBIENT_PRESSURE, 40.0D, 0.0D), Alarm.LID_FLOODED);
        check(helper, reactor(100.0D, 0.0D, 500.0D, 40.0D, 0.0D), Alarm.LID_PRESSURISED);
        check(helper, reactor(100.0D, 0.0D, HeatTuning.AMBIENT_PRESSURE, 250.0D, 0.0D), Alarm.LID_FUEL_HOT);
        check(helper, reactor(100.0D, 0.0D, HeatTuning.AMBIENT_PRESSURE, 40.0D, 5.0D), Alarm.LID_HYDROGEN);
        helper.succeed();
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 400, batch = "refuelling_kinetics")
    public static void aGrappleOnARopeTakesThePlaceOfTheMagnet(GameTestHelper helper) {
        BlockPos floor = new BlockPos(4, 1, 4);
        BlockPos pulley = floor.above(8);
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(pulley, AllBlocks.ROPE_PULLEY.getDefaultState()
                .setValue(HorizontalAxisKineticBlock.HORIZONTAL_AXIS, Direction.Axis.X));
        helper.setBlock(pulley.below(), AllBlocks.ROPE.getDefaultState());
        helper.setBlock(pulley.below(2), AllBlocks.ROPE.getDefaultState());
        helper.setBlock(pulley.below(3), SplittheAtom.FUEL_GRAPPLE.get());
        BlockPos motor = pulley.west();
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.EAST));
        helper.runAfterDelay(2L, () -> spin(helper, motor, 32));
        boolean[] done = { false };
        helper.onEachTick(() -> {
            if (done[0] || !(helper.getBlockState(floor.above()).getBlock() instanceof FuelGrappleBlock)) {
                return;
            }
            done[0] = true;
            spin(helper, motor, 0);
            for (int y = 2; y < 8; y++) {
                helper.assertBlockNotPresent(AllBlocks.PULLEY_MAGNET.get(), floor.above(y));
            }
            helper.assertBlockPresent(AllBlocks.ROPE.get(), floor.above(2));
            helper.runAfterDelay(10L, () -> finish(helper, motor, floor, pulley));
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 600, batch = "refuelling_kinetics")
    public static void aGrappleOnAPistonTakesThePlaceOfTheHead(GameTestHelper helper) {
        BlockPos piston = new BlockPos(8, 12, 8);
        helper.setBlock(piston, AllBlocks.MECHANICAL_PISTON.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN)
                .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true)
                .setValue(MechanicalPistonBlock.STATE, MechanicalPistonBlock.PistonState.EXTENDED));
        helper.setBlock(piston.above(), AllBlocks.PISTON_EXTENSION_POLE.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN));
        helper.setBlock(piston.above(2), AllBlocks.PISTON_EXTENSION_POLE.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN));
        helper.setBlock(piston.below(), SplittheAtom.FUEL_GRAPPLE.get());
        BlockPos motor = piston.east();
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.WEST));
        int[] phase = { 0 };
        helper.runAfterDelay(2L, () -> spin(helper, motor, -64));
        helper.onEachTick(() -> {
            if (phase[0] == 0 && helper.getBlockState(piston.below(3)).getBlock() instanceof FuelGrappleBlock) {
                phase[0] = 1;
                assertNoHead(helper, piston);
                helper.assertTrue(MechanicalPistonBlock.isExtensionPole(helper.getBlockState(piston.below())),
                        "pushed out, the grapple should ride on the poles");
                spin(helper, motor, 64);
            } else if (phase[0] == 1 && helper.getBlockState(piston.below()).getBlock() instanceof FuelGrappleBlock
                    && MechanicalPistonBlock.isExtensionPole(helper.getBlockState(piston.above(2)))) {
                phase[0] = 2;
                assertNoHead(helper, piston);
                spin(helper, motor, 0);
                helper.runAfterDelay(10L, () -> finish(helper, motor, piston.below(4), piston.above(3)));
            }
        });
    }

    private static void assertNoHead(GameTestHelper helper, BlockPos piston) {
        for (int y = -6; y <= 6; y++) {
            helper.assertTrue(!(helper.getBlockState(piston.above(y)).getBlock() instanceof MechanicalPistonHeadBlock),
                    "the grapple should replace the piston head, but a head turned up at " + piston.above(y));
        }
    }

    private static void finish(GameTestHelper helper, BlockPos motor, BlockPos from, BlockPos to) {
        helper.setBlock(motor, Blocks.AIR);
        for (int y = from.getY(); y <= to.getY(); y++) {
            helper.setBlock(new BlockPos(from.getX(), y, from.getZ()), Blocks.AIR);
        }
        helper.succeed();
    }

    private static void spin(GameTestHelper helper, BlockPos motor, int rpm) {
        if (helper.getBlockEntity(motor) instanceof CreativeMotorBlockEntity creative) {
            creative.generatedSpeed.setValue(rpm);
        }
    }

    private static void check(GameTestHelper helper, SystemReading reactor, Alarm expected) {
        SystemReading lid = LidPermit.of(reactor);
        helper.assertTrue(lid.active(expected), expected.id() + " should light");
        helper.assertTrue(!lid.active(Alarm.LID_SAFE), "and the lid is not safe with " + expected.id());
    }

    private static SystemReading reactor(double rods, double coolant, double pressure, double clad, double hydrogen) {
        return SystemReading.builder(SystemKind.REACTOR)
                .value(Channel.ROD_INSERTION, rods, 100.0D)
                .value(Channel.COOLANT_LEVEL, coolant, 100.0D)
                .value(Channel.PRESSURE, pressure, 24000.0D)
                .value(Channel.CLADDING_TEMPERATURE, clad, 2000.0D)
                .value(Channel.VESSEL_HYDROGEN, hydrogen, 1000.0D)
                .build();
    }

    private static boolean latched(GameTestHelper helper, BlockPos pos) {
        BlockState state = helper.getBlockState(pos);
        return state.getBlock() instanceof FuelGrappleBlock && state.getValue(FuelGrappleBlock.LATCHED);
    }

    private static void assertWholeLid(GameTestHelper helper, Contraption lift) {
        for (int dx = -RADIUS - 1; dx <= RADIUS + 1; dx++) {
            for (int dz = -RADIUS - 1; dz <= RADIUS + 1; dz++) {
                if (!SteelVatStructure.inFootprint(dx, dz, RADIUS)) {
                    continue;
                }
                BlockPos at = lid(new BlockPos(dx, 0, dz));
                StructureBlockInfo info = captured(helper, lift, at);
                helper.assertTrue(info != null && info.state().getBlock() instanceof SteelVatBlock,
                        "the whole lid should lift as one, " + at + " stayed behind");
                helper.assertTrue(captured(helper, lift, at.below()) == null
                        || captured(helper, lift, at.below()).state().getBlock() instanceof ControlRodBlock,
                        "but nothing under the lid at " + at.below() + " should come with it");
            }
        }
        helper.assertTrue(captured(helper, lift, CENTER.above(1)) == null, "the fuel must stay in the core");
    }

    private static Contraption search(GameTestHelper helper, BlockPos start) {
        PulleyContraption contraption = new PulleyContraption(0);
        try {
            helper.assertTrue(contraption.assemble(helper.getLevel(), helper.absolutePos(start)),
                    "the contraption at " + start + " should assemble");
        } catch (AssemblyException e) {
            helper.fail("the contraption at " + start + " refused to assemble: " + e.getMessage());
        }
        return contraption;
    }

    private static void move(GameTestHelper helper, Contraption contraption, int up) {
        contraption.getStorage().initialize();
        contraption.removeBlocksFromWorld(helper.getLevel(), BlockPos.ZERO);
        contraption.addBlocksToWorld(helper.getLevel(), new StructureTransform(contraption.anchor.above(up),
                0.0F, 0.0F, 0.0F));
    }

    private static StructureBlockInfo captured(GameTestHelper helper, Contraption contraption, BlockPos at) {
        return contraption.getBlocks().get(helper.absolutePos(at).subtract(contraption.anchor));
    }

    private static BlockPos lid(BlockPos cell) {
        return CENTER.offset(cell.getX(), LID, cell.getZ());
    }

    private static SteelVatBlockEntity controller(GameTestHelper helper) {
        return helper.getBlockEntity(CENTER) instanceof SteelVatBlockEntity vat ? vat : null;
    }

    private static void pistonDrive(GameTestHelper helper) {
        helper.setBlock(lid(DRIVEN), ControlRodGuideBlock.rodPlaced(
                SplittheAtom.CONTROL_ROD_GUIDE.get().defaultBlockState()));
        helper.setBlock(lid(DRIVEN).below(), SplittheAtom.CONTROL_ROD.get());
        for (int y = 1; y <= STROKE; y++) {
            helper.setBlock(lid(DRIVEN).above(y), SplittheAtom.CONTROL_ROD.get());
        }
        BlockPos piston = lid(DRIVEN).above(STROKE + 1);
        helper.setBlock(piston, AllBlocks.STICKY_MECHANICAL_PISTON.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN)
                .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true));
        for (int i = 1; i <= STROKE; i++) {
            helper.setBlock(piston.above(i), AllBlocks.PISTON_EXTENSION_POLE.getDefaultState()
                    .setValue(BlockStateProperties.FACING, Direction.DOWN));
        }
        BlockPos motor = piston.east();
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.WEST));
        if (helper.getBlockEntity(motor) instanceof CreativeMotorBlockEntity creative) {
            creative.generatedSpeed.setValue(0);
        }
    }

    private static void build(GameTestHelper helper) {
        for (int y = 0; y <= LID; y++) {
            for (int dx = -RADIUS - 1; dx <= RADIUS + 1; dx++) {
                for (int dz = -RADIUS - 1; dz <= RADIUS + 1; dz++) {
                    boolean part = y == 0 || y == LID ? SteelVatStructure.inFootprint(dx, dz, RADIUS)
                            : SteelVatStructure.isWall(dx, dz, RADIUS);
                    if (!part) {
                        continue;
                    }
                    BlockPos at = CENTER.offset(dx, y, dz);
                    if (y == LID && dx == EMPTY.getX() && dz == EMPTY.getZ()) {
                        helper.setBlock(at, SplittheAtom.CONTROL_ROD_GUIDE.get());
                    } else {
                        helper.setBlock(at, y == LID ? SplittheAtom.REACTOR_GLASS_CASING.get()
                                : SplittheAtom.STEEL_VAT.get());
                    }
                }
            }
        }
        for (int y = 1; y < LID; y++) {
            helper.setBlock(CENTER.offset(0, y, 0), SplittheAtom.FUEL_ROD.get());
        }
    }
}
