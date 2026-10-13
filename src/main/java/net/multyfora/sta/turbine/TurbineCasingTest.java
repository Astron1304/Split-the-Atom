package net.multyfora.sta.turbine;

import com.simibubi.create.AllItems;

import net.multyfora.sta.SplittheAtom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class TurbineCasingTest {

    private static BlockPos smallA() {
        return new BlockPos(3, 4, 4);
    }

    private static BlockPos smallB() {
        return new BlockPos(4, 4, 4);
    }

    private static BlockPos big() {
        return new BlockPos(5, 4, 4);
    }

    private static BlockState turbine(boolean isBig) {
        return (isBig ? SplittheAtom.BIG_TURBINE.get() : SplittheAtom.SMALL_TURBINE.get())
                .defaultBlockState()
                .setValue(SmallTurbineBlock.AXIS, Direction.Axis.X);
    }

    private static void standLine(GameTestHelper helper) {
        helper.setBlock(smallA(), turbine(false));
        helper.setBlock(smallB(), turbine(false));
        helper.setBlock(big(), turbine(true));
    }

    private static Player encaseLine(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(SplittheAtom.STEEL_CASING_ITEM.get(), 3));
        helper.useBlock(smallB(), player);
        return player;
    }

    private static void assertStructural(GameTestHelper helper, BlockPos pos, boolean expected) {
        boolean present = helper.getBlockState(pos).is(SplittheAtom.TURBINE_CASING_STRUCTURE.get());
        helper.assertTrue(present == expected,
                "expected " + pos + " to " + (expected ? "" : "not ") + "be part of the casing structure");
    }

    @GameTest(template = "turbineplanttest")
    public static void casingTheLinePicksSizesPerBlock(GameTestHelper helper) {
        standLine(helper);

        Player player = encaseLine(helper);

        helper.assertTrue(helper.getBlockState(smallA()).getValue(SmallTurbineBlock.CASING) == TurbineCasing.SMALL,
                "a small turbine next to a small one should keep the small casing");
        helper.assertTrue(helper.getBlockState(smallB()).getValue(SmallTurbineBlock.CASING) == TurbineCasing.MEDIUM,
                "a small turbine feeding into a big one should take the medium casing");
        helper.assertTrue(helper.getBlockState(big()).getValue(SmallTurbineBlock.CASING) == TurbineCasing.BIG,
                "a big turbine should take the big casing");
        helper.assertTrue(player.getMainHandItem().isEmpty(),
                "one casing per turbine should have been consumed");
        helper.succeed();
    }

    @GameTest(template = "turbineplanttest")
    public static void theFootprintBecomesTangible(GameTestHelper helper) {
        standLine(helper);

        encaseLine(helper);

        assertStructural(helper, new BlockPos(3, 4, 5), true);
        assertStructural(helper, new BlockPos(3, 5, 4), true);
        assertStructural(helper, new BlockPos(5, 4, 5), true);
        assertStructural(helper, new BlockPos(5, 0, 4), true);
        assertStructural(helper, new BlockPos(5, 8, 4), true);
        helper.assertTrue(helper.getBlockState(smallA()).is(SplittheAtom.SMALL_TURBINE.get()),
                "the turbine cell itself should stay clear");
        helper.succeed();
    }

    @GameTest(template = "turbineplanttest")
    public static void casingTheLineOnlySpendsWhatIsHeld(GameTestHelper helper) {
        standLine(helper);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new ItemStack(SplittheAtom.STEEL_CASING_ITEM.get(), 2));
        helper.useBlock(smallB(), player);

        helper.assertTrue(helper.getBlockState(smallB()).getValue(SmallTurbineBlock.CASING) != TurbineCasing.NONE,
                "the clicked turbine should be encased first");
        helper.assertTrue(helper.getBlockState(big()).getValue(SmallTurbineBlock.CASING) != TurbineCasing.NONE,
                "the next turbine in the line should use the second casing");
        helper.assertTrue(helper.getBlockState(smallA()).getValue(SmallTurbineBlock.CASING) == TurbineCasing.NONE,
                "the last turbine should stay bare when no casings are left");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "both held casings should have been consumed");
        helper.succeed();
    }

    @GameTest(template = "turbineplanttest")
    public static void sneakWrenchingStripsTheLineAndReturnsCasings(GameTestHelper helper) {
        standLine(helper);
        encaseLine(helper);

        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
        helper.useBlock(smallA(), player);

        for (BlockPos pos : new BlockPos[] { smallA(), smallB(), big() }) {
            helper.assertTrue(helper.getBlockState(pos).getValue(SmallTurbineBlock.CASING) == TurbineCasing.NONE,
                    "stripping the line should clear the casing");
        }
        assertStructural(helper, new BlockPos(3, 4, 5), false);
        assertStructural(helper, new BlockPos(5, 0, 4), false);
        helper.assertTrue(countCasings(player) == 3, "stripping the line should return one casing per turbine");
        helper.succeed();
    }

    @GameTest(template = "turbineplanttest")
    public static void breakingAStructuralBlockStripsTheLine(GameTestHelper helper) {
        standLine(helper);
        encaseLine(helper);

        helper.destroyBlock(new BlockPos(3, 4, 5));

        for (BlockPos pos : new BlockPos[] { smallA(), smallB(), big() }) {
            helper.assertTrue(helper.getBlockState(pos).getValue(SmallTurbineBlock.CASING) == TurbineCasing.NONE,
                    "breaking part of the casing should strip the whole line");
        }
        assertStructural(helper, new BlockPos(5, 0, 4), false);
        helper.succeed();
    }

    @GameTest(template = "turbineplanttest")
    public static void breakingAnEncasedTurbineClearsTheFootprint(GameTestHelper helper) {
        standLine(helper);
        encaseLine(helper);

        helper.destroyBlock(smallA());

        assertStructural(helper, new BlockPos(3, 4, 5), false);
        assertStructural(helper, new BlockPos(3, 5, 4), false);
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void breakingAnEncasedTurbineDropsItsCasing(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 2, 1),
                turbine(false).setValue(SmallTurbineBlock.CASING, TurbineCasing.SMALL));
        BlockPos absolute = helper.absolutePos(new BlockPos(1, 2, 1));

        boolean dropped = Block.getDrops(helper.getLevel().getBlockState(absolute), helper.getLevel(), absolute, null)
                .stream()
                .anyMatch(stack -> stack.is(SplittheAtom.STEEL_CASING_ITEM.get()));

        helper.assertTrue(dropped, "an encased turbine should drop its casing along with the turbine");
        helper.succeed();
    }

    private static int countCasings(Player player) {
        Item casing = SplittheAtom.STEEL_CASING_ITEM.get();
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(casing)) {
                count += stack.getCount();
            }
        }
        return count;
    }
}
