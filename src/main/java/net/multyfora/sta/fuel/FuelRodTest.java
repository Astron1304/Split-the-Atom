package net.multyfora.sta.fuel;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class FuelRodTest {

    private static final BlockPos BOTTOM = new BlockPos(1, 1, 1);
    private static final BlockPos MIDDLE = BOTTOM.above();
    private static final BlockPos TOP = MIDDLE.above();

    @GameTest(template = "empty3x3x4")
    public static void stackedRodsJoinIntoOneColumn(GameTestHelper helper) {
        placeRod(helper, BOTTOM);
        assertPart(helper, BOTTOM, FuelRodPart.SINGLE);

        placeRod(helper, MIDDLE);
        assertPart(helper, BOTTOM, FuelRodPart.BOTTOM);
        assertPart(helper, MIDDLE, FuelRodPart.TOP);

        placeRod(helper, TOP);
        assertPart(helper, BOTTOM, FuelRodPart.BOTTOM);
        assertPart(helper, MIDDLE, FuelRodPart.MIDDLE);
        assertPart(helper, TOP, FuelRodPart.TOP);

        helper.setBlock(MIDDLE, Blocks.AIR);
        assertPart(helper, BOTTOM, FuelRodPart.SINGLE);
        assertPart(helper, TOP, FuelRodPart.SINGLE);
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void rodsIgnoreSideNeighbours(GameTestHelper helper) {
        placeRod(helper, BOTTOM);
        placeRod(helper, BOTTOM.east());
        assertPart(helper, BOTTOM, FuelRodPart.SINGLE);
        assertPart(helper, BOTTOM.east(), FuelRodPart.SINGLE);
        helper.succeed();
    }

    private static void placeRod(GameTestHelper helper, BlockPos pos) {
        BlockPos absolute = helper.absolutePos(pos);
        helper.getLevel().setBlockAndUpdate(absolute, Block.updateFromNeighbourShapes(
                SplittheAtom.FUEL_ROD.get().defaultBlockState(), helper.getLevel(), absolute));
    }

    private static void assertPart(GameTestHelper helper, BlockPos pos, FuelRodPart expected) {
        FuelRodPart part = helper.getBlockState(pos).getValue(FuelRodBlock.PART);
        helper.assertTrue(part == expected, "rod at " + pos + " should be " + expected + ", reading " + part);
    }
}
