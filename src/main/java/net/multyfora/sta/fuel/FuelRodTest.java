package net.multyfora.sta.fuel;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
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

    @GameTest(template = "empty3x3x4")
    public static void rodsBurnUpOverTheirLife(GameTestHelper helper) {
        placeRod(helper, BOTTOM);
        FuelRodBlockEntity rod = (FuelRodBlockEntity) helper.getBlockEntity(BOTTOM);
        rod.irradiate(1.0D, Burnup.LIFE_TICKS / 2L);
        helper.assertTrue(Math.abs(rod.getBurnup() - 0.5F) < 1.0E-3F, "half a life should burn half, reading "
                + rod.getBurnup());
        rod.irradiate(Burnup.fuelLeft(rod.getBurnup()), Burnup.LIFE_TICKS / 2L);
        helper.assertTrue(rod.getBurnup() == 1.0F, "a full life should deplete the rod, reading " + rod.getBurnup());
        helper.assertTrue(Burnup.tint(1.0F) != Burnup.tint(0.0F), "a depleted rod should be darker");

        ItemStack mined = new ItemStack(SplittheAtom.FUEL_ROD_ITEM.get());
        mined.applyComponents(rod.collectComponents());
        helper.assertTrue(Burnup.get(mined) == 1.0F, "a mined rod should keep its burnup");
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
