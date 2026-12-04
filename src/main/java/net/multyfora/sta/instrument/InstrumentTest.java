package net.multyfora.sta.instrument;

import net.multyfora.sta.PlantBuilder;
import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.condenser.CondenserBlockEntity;
import net.multyfora.sta.pressuriser.PressuriserTest;

import java.util.concurrent.atomic.AtomicBoolean;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class InstrumentTest {

    private static final BlockPos PRESSURISER = new BlockPos(1, 1, 1);
    private static final BlockPos LINK = new BlockPos(1, 3, 1);

    private static SystemLinkBlockEntity link(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, Instruments.SYSTEM_LINK.get().defaultBlockState().setValue(SystemLinkBlock.FACING,
                Direction.UP));
        return (SystemLinkBlockEntity) helper.getBlockEntity(at);
    }

    private static InstrumentBlockEntity instrument(GameTestHelper helper, BlockState state, BlockPos at,
            String shown) {
        helper.setBlock(at, state.setValue(InstrumentBlock.FACING, Direction.EAST));
        InstrumentBlockEntity instrument = (InstrumentBlockEntity) helper.getBlockEntity(at);
        instrument.linkTo(helper.absolutePos(LINK), shown);
        return instrument;
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void aLinkReadsAStillPressuriserAndLightsItsIdleLamp(GameTestHelper helper) {
        PressuriserTest.place(helper, PRESSURISER, Direction.NORTH, 0);
        SystemLinkBlockEntity link = link(helper, LINK);
        BlockPos lamp = new BlockPos(2, 1, 1);
        instrument(helper, Instruments.WARNING_LIGHT.get().defaultBlockState(), lamp, Alarm.IDLE.id());
        helper.succeedWhen(() -> {
            SystemReading reading = link.reading();
            helper.assertTrue(reading != null && reading.kind() == SystemKind.PRESSURISER, "no pressuriser reading");
            helper.assertTrue(reading.active(Alarm.IDLE), "idle alarm off");
            helper.assertBlockProperty(lamp, InstrumentBlock.LIT, true);
            helper.assertTrue(helper.getLevel().getSignal(helper.absolutePos(lamp), Direction.EAST) == 15,
                    "lamp gives no signal");
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void aGaugeGivesAComparatorLevelForItsChannel(GameTestHelper helper) {
        PressuriserTest.place(helper, PRESSURISER, Direction.NORTH, 256);
        link(helper, LINK);
        InstrumentBlockEntity gauge = instrument(helper, Instruments.ANALOGUE_GAUGE.get().defaultBlockState(),
                new BlockPos(2, 2, 1), Channel.SET_POINT.id());
        helper.succeedWhen(() -> helper.assertTrue(gauge.comparatorLevel() == 15,
                "comparator " + gauge.comparatorLevel()));
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 60)
    public static void aLinkOnNothingHasNoReading(GameTestHelper helper) {
        SystemLinkBlockEntity link = link(helper, LINK);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(link.reading() == null, "reading from nothing");
            helper.succeed();
        });
    }

    private static SystemReading probe(GameTestHelper helper, BlockPos relative) {
        return SystemProbe.probe(helper.getLevel(), helper.absolutePos(relative), new SystemProbe.Memory());
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void aReactorItsControlRodAndAFuelRodEachReadTheirOwnData(GameTestHelper helper) {
        BlockPos centre = new BlockPos(7, 1, 7);
        PlantBuilder plant = new PlantBuilder(helper.getLevel(), helper.absolutePos(centre));
        plant.vat(1, 5, SplittheAtom.FUEL_ROD.get().defaultBlockState());
        helper.runAfterDelay(40L, () -> {
            SystemReading reactor = probe(helper, centre.offset(2, 2, 0));
            helper.assertTrue(reactor != null && reactor.kind() == SystemKind.REACTOR, "no reactor reading");
            SystemReading rod = probe(helper, centre.offset(0, 5, 0));
            helper.assertTrue(rod != null && rod.kind() == SystemKind.CONTROL_ROD, "no control rod reading");
            helper.assertTrue(Math.abs(rod.value(Channel.ROD_INSERTION) - reactor.value(Channel.ROD_INSERTION)) < 0.5F,
                    "one channel, so the rod and the reactor agree: " + rod.value(Channel.ROD_INSERTION) + " vs "
                            + reactor.value(Channel.ROD_INSERTION));
            helper.assertTrue(rod.value(Channel.ROD_INSERTION) < 100.0F, "rods are parked out");
            SystemReading fuel = probe(helper, centre.offset(1, 1, 0));
            helper.assertTrue(fuel != null && fuel.kind() == SystemKind.FUEL_ROD, "no fuel rod reading");
            helper.assertTrue(fuel.active(Alarm.FUEL_OK) && !fuel.active(Alarm.FUEL_SPENT), "fresh fuel is good");
            helper.assertTrue(fuel.value(Channel.ENRICHMENT) > 0.0F, "fuel has an enrichment");
            helper.succeed();
        });
    }

    private static final BlockPos CONDENSER = new BlockPos(4, 2, 4);

    private static void condenser(GameTestHelper helper, int sizeX) {
        for (int x = 0; x < sizeX; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = 0; z < 3; z++) {
                    helper.setBlock(CONDENSER.offset(x, y, z), SplittheAtom.CONDENSER.get());
                }
            }
        }
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 300)
    public static void aCondenserWarnsWithoutCoolingWaterAndRunsWithIt(GameTestHelper helper) {
        condenser(helper, 3);
        AtomicBoolean cooled = new AtomicBoolean();
        helper.onEachTick(() -> {
            if (!(helper.getBlockEntity(CONDENSER) instanceof CondenserBlockEntity head) || !head.isFormed()) {
                return;
            }
            head.receiveSteam(40);
            if (cooled.get()) {
                IFluidHandler in = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                        helper.absolutePos(CONDENSER), Direction.WEST);
                IFluidHandler out = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                        helper.absolutePos(CONDENSER.offset(2, 0, 0)), Direction.EAST);
                if (in != null && out != null) {
                    out.drain(200, FluidAction.EXECUTE);
                    in.fill(new FluidStack(Fluids.WATER, 200), FluidAction.EXECUTE);
                }
            }
        });
        helper.runAfterDelay(40L, () -> {
            SystemReading dry = probe(helper, CONDENSER);
            helper.assertTrue(dry.kind() == SystemKind.CONDENSER && dry.active(Alarm.NO_COOLANT),
                    "dry tubes raise no cooling water");
            helper.assertTrue(!dry.active(Alarm.NOT_FORMED), "a 3x3x3 box is formed");
            cooled.set(true);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(cooled.get(), "still dry");
            SystemReading wet = probe(helper, CONDENSER);
            helper.assertTrue(!wet.active(Alarm.NO_COOLANT), "cooling water clears the alarm");
            helper.assertTrue(wet.active(Alarm.CONDENSER_RUNNING), "and it condenses");
            helper.assertTrue(wet.value(Channel.CONDENSING) > 0.0F, "at a rate");
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 100)
    public static void aTooLongCondenserReadsNotFormed(GameTestHelper helper) {
        condenser(helper, 7);
        helper.runAfterDelay(20L, () -> {
            SystemReading reading = probe(helper, CONDENSER);
            helper.assertTrue(reading != null && reading.active(Alarm.NOT_FORMED), "seven long cannot form");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 100)
    public static void aCoolingTowerReportsItsBasin(GameTestHelper helper) {
        BlockPos foot = new BlockPos(4, 2, 4);
        helper.setBlock(foot, SplittheAtom.COOLING_TOWER_BASIN.get());
        helper.setBlock(foot.above(5), SplittheAtom.COOLING_TOWER_SPRAY.get());
        helper.runAfterDelay(5L, () -> {
            SystemReading empty = probe(helper, foot);
            helper.assertTrue(empty.kind() == SystemKind.COOLING_TOWER, "no tower reading");
            helper.assertTrue(empty.active(Alarm.LOW_BASIN) && !empty.active(Alarm.NO_BASIN),
                    "an empty basin is low, but present");
            IFluidHandler spray = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                    helper.absolutePos(foot.above(5)), Direction.UP);
            spray.fill(new FluidStack(Fluids.WATER, 50), FluidAction.EXECUTE);
        });
        helper.runAfterDelay(8L, () -> {
            SystemReading wet = probe(helper, foot.above(5));
            helper.assertTrue(wet.value(Channel.BASIN_LEVEL) > 0.0F, "sprayed water reaches the basin");
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 100)
    public static void aSprayOverNothingHasNoBasin(GameTestHelper helper) {
        BlockPos spray = new BlockPos(7, 8, 7);
        helper.setBlock(spray, SplittheAtom.COOLING_TOWER_SPRAY.get());
        helper.runAfterDelay(5L, () -> {
            SystemReading reading = probe(helper, spray);
            helper.assertTrue(reading != null && reading.active(Alarm.NO_BASIN), "a spray over nothing has no basin");
            helper.succeed();
        });
    }
}
