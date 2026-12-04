package net.multyfora.sta.reactor;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.instrument.Alarm;
import net.multyfora.sta.instrument.Channel;
import net.multyfora.sta.instrument.SystemKind;
import net.multyfora.sta.instrument.SystemProbe;
import net.multyfora.sta.instrument.SystemReading;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class ReactorFaultTest {

    private static final BlockPos CENTER = new BlockPos(7, 2, 7);

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void aStuckOpenReliefKeepsVentingBelowItsSetPoint(GameTestHelper helper) {
        buildSealed(helper);
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.fillWithWater(1.0F);
            vat.setTemperature(500.0D);
            helper.runAfterDelay(5L, () -> {
                helper.assertTrue(!vat.isRelieving(), "at 2.6 MPa a healthy relief stays shut");
                int before = vat.getTank().getFluidAmount();
                vat.setReliefFault(SteelVatBlockEntity.ReliefFault.STUCK_OPEN);
                helper.runAfterDelay(10L, () -> {
                    helper.assertTrue(vat.isReliefStuck(), "a stuck valve should vent far below 17.2 MPa");
                    helper.assertTrue(vat.getTank().getFluidAmount() < before, "and blow coolant out");
                    helper.assertTrue(probe(helper).active(Alarm.RELIEF_STUCK), "the reactor link should show it");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void aReliefThatFailedShutLetsTheVesselRupture(GameTestHelper helper) {
        ReactorAccidents.setBreakBlocks(false);
        buildSealed(helper);
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.fillWithWater(1.0F);
            vat.setReliefFault(SteelVatBlockEntity.ReliefFault.FAILED_SHUT);
            vat.setTemperature(730.0D);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(ReactorAccidents.lastPower() > 0.0F, "past 24 MPa with no relief the vessel bursts");
            int lid = 0;
            int left = 0;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (SteelVatStructure.inFootprint(dx, dz, 1)) {
                        lid++;
                        if (helper.getBlockState(CENTER.offset(dx, 4, dz)).is(SplittheAtom.REACTOR_GLASS_CASING.get())) {
                            left++;
                        }
                    }
                }
            }
            helper.assertTrue(left < lid, "the burst should blow out part of the lid, " + left + " of " + lid + " left");
            ReactorAccidents.setBreakBlocks(true);
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 200)
    public static void aBreakDrainsTheVatAndShowsOnTheLink(GameTestHelper helper) {
        build(helper);
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            vat.fillWithWater(1.0F);
            int before = vat.getTank().getFluidAmount();
            vat.setBreakFlow(200.0D);
            helper.runAfterDelay(20L, () -> {
                helper.assertTrue(vat.getTank().getFluidAmount() < before - 500, "a 200 mB/t break should drain it");
                helper.assertTrue(probe(helper).active(Alarm.COOLANT_LEAK), "and light the coolant leak alarm");
                vat.setBreakFlow(0.0D);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 100)
    public static void scramFillsTheChannelAndEjectionEmptiesIt(GameTestHelper helper) {
        build(helper);
        helper.setBlock(CENTER.offset(0, 3, 0), SplittheAtom.CONTROL_ROD.get());
        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity vat = controller(helper);
            int inserted = ReactorFaults.scram(helper.getLevel(), vat);
            helper.assertTrue(inserted == 2, "the two empty cells under the rod tip should fill, filled " + inserted);
            helper.assertBlockPresent(SplittheAtom.CONTROL_ROD.get(), CENTER.offset(0, 1, 0));
            int removed = ReactorFaults.ejectRods(helper.getLevel(), vat);
            helper.assertTrue(removed == 3, "ejection should take all three out, took " + removed);
            helper.succeed();
        });
    }

    @GameTest(template = "empty16x32x16", timeoutTicks = 100)
    public static void anAreaMonitorReadsHydrogenInTheRoom(GameTestHelper helper) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 0; dy <= 4; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 || dy == 0 || dy == 4 || Math.abs(dz) == 2) {
                        helper.setBlock(CENTER.offset(dx, dy, dz), Blocks.STONE);
                    }
                }
            }
        }
        BlockPos link = helper.absolutePos(CENTER.offset(-1, 2, 0));
        BlockPos wall = helper.absolutePos(CENTER.offset(-2, 2, 0));
        helper.runAfterDelay(2L, () -> {
            SystemReading clean = SystemProbe.probe(helper.getLevel(), wall, link, new SystemProbe.Memory());
            helper.assertTrue(clean != null && clean.kind() == SystemKind.AREA && !clean.active(Alarm.HYDROGEN_BURNABLE),
                    "a link on a plain wall should read the air around it");
            HydrogenClouds.release(helper.getLevel(), helper.absolutePos(CENTER.offset(0, 3, 0)), 150.0D);
            SystemReading gas = SystemProbe.probe(helper.getLevel(), wall, link, new SystemProbe.Memory());
            helper.assertTrue(gas.active(Alarm.HYDROGEN_BURNABLE) && gas.value(Channel.AIR_HYDROGEN) > 4.0F,
                    "150 mol in the room is past 4%, it reads " + gas.value(Channel.AIR_HYDROGEN));
            helper.succeed();
        });
    }

    private static SystemReading probe(GameTestHelper helper) {
        return SystemProbe.probe(helper.getLevel(), helper.absolutePos(CENTER.offset(2, 1, 0)),
                new SystemProbe.Memory());
    }

    private static SteelVatBlockEntity controller(GameTestHelper helper) {
        return helper.getBlockEntity(CENTER) instanceof SteelVatBlockEntity vat ? vat : null;
    }

    private static void buildSealed(GameTestHelper helper) {
        build(helper);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (SteelVatStructure.inFootprint(dx, dz, 1)) {
                    helper.setBlock(CENTER.offset(dx, 4, dz), SplittheAtom.REACTOR_GLASS_CASING.get());
                }
            }
        }
    }

    private static void build(GameTestHelper helper) {
        for (int y = 0; y < 4; y++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean part = y == 0 ? SteelVatStructure.inFootprint(dx, dz, 1)
                            : SteelVatStructure.isWall(dx, dz, 1);
                    if (part) {
                        helper.setBlock(CENTER.offset(dx, y, dz), SplittheAtom.STEEL_VAT.get());
                    }
                }
            }
        }
    }
}
