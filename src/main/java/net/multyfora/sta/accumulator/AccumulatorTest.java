package net.multyfora.sta.accumulator;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.cable.CableConnectorBlock;
import net.multyfora.sta.cable.CableConnectorBlockEntity;
import net.multyfora.sta.cable.ConnectorMode;
import net.multyfora.sta.cable.CableShape;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class AccumulatorTest {

    private static final String PLOT = "empty16x32x16";

    private static void fill(GameTestHelper helper, BlockPos from, int width, int height) {
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                for (int z = 0; z < width; z++) {
                    helper.setBlock(from.offset(x, y, z), SplittheAtom.ACCUMULATOR.get());
                }
            }
        }
    }

    private static AccumulatorBlockEntity head(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(relative)) instanceof AccumulatorBlockEntity be
                ? be.getControllerBE() : null;
    }

    private static IEnergyStorage side(GameTestHelper helper, BlockPos relative, Direction side) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(relative), side);
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void blocksJoinIntoOneBank(GameTestHelper helper) {
        BlockPos from = new BlockPos(3, 2, 3);
        fill(helper, from, 2, 3);
        helper.runAfterDelay(8, () -> {
            AccumulatorBlockEntity head = head(helper, from.offset(1, 2, 1));
            helper.assertTrue(head != null && head.blocks() == 12, "one bank of twelve");
            helper.assertTrue(head.capacity() == 12 * AccumulatorTuning.FE_PER_BLOCK, "capacity " + head.capacity());
            BlockState top = helper.getBlockState(from.offset(0, 2, 0));
            BlockState middle = helper.getBlockState(from.offset(1, 1, 1));
            helper.assertTrue(top.getValue(AccumulatorBlock.TOP) && !top.getValue(AccumulatorBlock.BOTTOM), "" + top);
            helper.assertTrue(!middle.getValue(AccumulatorBlock.TOP) && !middle.getValue(AccumulatorBlock.BOTTOM),
                    "" + middle);
            helper.assertTrue(middle.getValue(AccumulatorBlock.WIDTH) == 2 && middle.getValue(AccumulatorBlock.X) == 1,
                    "" + middle);
            helper.succeed();
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void takesAndGivesOnEverySideAndShowsItsCharge(GameTestHelper helper) {
        BlockPos from = new BlockPos(3, 2, 3);
        fill(helper, from, 1, 2);
        helper.runAfterDelay(8, () -> {
            IEnergyStorage side = side(helper, from, Direction.NORTH);
            IEnergyStorage top = side(helper, from.above(), Direction.UP);
            helper.assertTrue(side.receiveEnergy(3_000_000, false) == 3_000_000, "charged");
            helper.assertTrue(top.extractEnergy(1000, false) == 1000, "the top gives");
            helper.assertTrue(side.extractEnergy(1000, false) == 1000, "a side gives");
            helper.assertTrue(top.receiveEnergy(2000, false) == 2000, "the top takes");
            helper.assertTrue(head(helper, from).energy() == 3_000_000, "left " + head(helper, from).energy());
            helper.runAfterDelay(AccumulatorTuning.SYNC_INTERVAL + 2, () -> {
                helper.assertTrue(helper.getBlockState(from).getValue(AccumulatorBlock.CHARGE) == 4, "bottom full");
                int upper = helper.getBlockState(from.above()).getValue(AccumulatorBlock.CHARGE);
                helper.assertTrue(upper == 2, "upper half full: " + upper);
                helper.succeed();
            });
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void aBrokenBankKeepsItsShareOfTheCharge(GameTestHelper helper) {
        BlockPos from = new BlockPos(3, 2, 3);
        fill(helper, from, 1, 2);
        helper.runAfterDelay(8, () -> {
            head(helper, from).setEnergy(1_000_000);
            helper.destroyBlock(from.above());
            helper.runAfterDelay(5, () -> {
                int left = head(helper, from).energy();
                helper.assertTrue(left == 500_000, "half the charge stays in the half that is left: " + left);
                helper.succeed();
            });
        });
    }

    private static void link(GameTestHelper helper, BlockPos lower, ConnectorMode below, ConnectorMode above) {
        fill(helper, lower, 1, 1);
        fill(helper, lower.above(4), 1, 1);
        helper.getLevel().setBlock(helper.absolutePos(lower.above()), SplittheAtom.CABLE_CONNECTOR.get()
                .defaultBlockState().setValue(CableConnectorBlock.FACING, Direction.DOWN), 3);
        helper.getLevel().setBlock(helper.absolutePos(lower.above(3)), SplittheAtom.CABLE_CONNECTOR.get()
                .defaultBlockState().setValue(CableConnectorBlock.FACING, Direction.UP), 3);
        helper.setBlock(lower.above(2), SplittheAtom.CABLE.get());
        CableShape.relay(helper.getLevel(), helper.absolutePos(lower.above(2)), Direction.UP);
        ((CableConnectorBlockEntity) helper.getBlockEntity(lower.above())).setMode(below);
        ((CableConnectorBlockEntity) helper.getBlockEntity(lower.above(3))).setMode(above);
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void aPullConnectorDrainsOneBankIntoAnother(GameTestHelper helper) {
        BlockPos lower = new BlockPos(3, 2, 3);
        link(helper, lower, ConnectorMode.PULL, ConnectorMode.PUSH);
        helper.runAfterDelay(8, () -> {
            head(helper, lower).setEnergy(100_000);
            helper.runAfterDelay(6, () -> {
                int moved = head(helper, lower.above(4)).energy();
                int left = head(helper, lower).energy();
                helper.assertTrue(moved == 100_000 && left == 0, "moved " + moved + ", left " + left);
                helper.succeed();
            });
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void pushConnectorsLetNothingOut(GameTestHelper helper) {
        BlockPos lower = new BlockPos(3, 2, 3);
        link(helper, lower, ConnectorMode.PUSH, ConnectorMode.PUSH);
        helper.runAfterDelay(8, () -> {
            head(helper, lower).setEnergy(100_000);
            helper.runAfterDelay(10, () -> {
                int moved = head(helper, lower.above(4)).energy();
                helper.assertTrue(moved == 0, "moved " + moved);
                helper.succeed();
            });
        });
    }

    @GameTest(template = PLOT, timeoutTicks = 100)
    public static void twoBanksOnAutoLevelOut(GameTestHelper helper) {
        BlockPos lower = new BlockPos(3, 2, 3);
        link(helper, lower, ConnectorMode.AUTO, ConnectorMode.AUTO);
        helper.runAfterDelay(8, () -> {
            head(helper, lower.above(4)).setEnergy(600_000);
            helper.runAfterDelay(20, () -> {
                int up = head(helper, lower.above(4)).energy();
                int down = head(helper, lower).energy();
                helper.assertTrue(up == 300_000 && down == 300_000, "upper " + up + ", lower " + down);
                helper.succeed();
            });
        });
    }
}
