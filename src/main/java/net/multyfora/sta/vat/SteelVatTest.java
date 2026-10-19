package net.multyfora.sta.vat;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;

@GameTestHolder(SplittheAtom.MODID)
public class SteelVatTest {

    private static final BlockPos ORIGIN = new BlockPos(1, 2, 1);

    @GameTest(template = "empty12x32x12")
    public static void hollowCupFormsAndHoldsFluid(GameTestHelper helper) {
        build(helper, ORIGIN, 5, 3);

        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity rim = vatAt(helper, ORIGIN.offset(4, 2, 2));
            helper.assertTrue(rim != null && rim.isFormed(), "a 5x5 cup with two wall layers should form");
            SteelVatBlockEntity controller = rim.getControllerBE();
            helper.assertTrue(controller != null && controller.getBlockPos().equals(helper.absolutePos(ORIGIN)),
                    "the floor's lowest north-west corner should lead, got "
                            + (controller == null ? null : controller.getBlockPos()));
            int capacity = 3 * 3 * 2 * FluidTankBlockEntity.getCapacityMultiplier();
            helper.assertTrue(controller.getTank().getCapacity() == capacity,
                    "capacity should be the 3x3x2 hollow, expected " + capacity + " got "
                            + controller.getTank().getCapacity());

            IFluidHandler handler = handlerAt(helper, ORIGIN.offset(4, 2, 2));
            helper.assertTrue(handler != null, "a rim block should expose the vat's fluid");
            int filled = handler.fill(new FluidStack(Fluids.WATER, 5000), FluidAction.EXECUTE);
            helper.assertTrue(filled == 5000, "the vat should take the water, took " + filled);
            helper.assertTrue(controller.getTank().getFluidAmount() == 5000,
                    "the water should land in the controller, reading " + controller.getTank().getFluidAmount());
            helper.succeed();
        });
    }

    @GameTest(template = "empty12x32x12")
    public static void largestCupForms(GameTestHelper helper) {
        build(helper, ORIGIN, 10, 4);

        helper.runAfterDelay(5L, () -> {
            SteelVatBlockEntity corner = vatAt(helper, ORIGIN);
            helper.assertTrue(corner != null && corner.isController(), "a 10x10 cup should form");
            helper.assertTrue(corner.getWidth() == 10 && corner.getHeight() == 4,
                    "and know its size, reading " + corner.getWidth() + "x" + corner.getHeight());
            helper.succeed();
        });
    }

    @GameTest(template = "empty12x32x12")
    public static void cupsOutsideTheSizeLimitsStayLoose(GameTestHelper helper) {
        build(helper, ORIGIN, 4, 3);
        BlockPos tooWide = ORIGIN.offset(0, 6, 0);
        build(helper, tooWide, 11, 2);

        helper.runAfterDelay(5L, () -> {
            helper.assertTrue(!vatAt(helper, ORIGIN).isFormed(), "a 4x4 cup is below the minimum");
            helper.assertTrue(!vatAt(helper, tooWide).isFormed(), "an 11x11 cup is above the maximum");
            helper.assertTrue(handlerAt(helper, ORIGIN) == null, "a loose block should not hold fluid");
            helper.succeed();
        });
    }

    @GameTest(template = "empty12x32x12")
    public static void filledInteriorDoesNotForm(GameTestHelper helper) {
        build(helper, ORIGIN, 5, 3);
        helper.setBlock(ORIGIN.offset(2, 1, 2), SplittheAtom.STEEL_VAT.get().defaultBlockState());

        helper.runAfterDelay(5L, () -> {
            helper.assertTrue(!vatAt(helper, ORIGIN).isFormed(), "a cup with a pillar on its floor is not hollow");
            helper.setBlock(ORIGIN.offset(2, 1, 2), Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(5L, () -> {
                helper.assertTrue(vatAt(helper, ORIGIN).isFormed(), "taking the pillar out should form it");
                helper.setBlock(ORIGIN.offset(2, 1, 2), Blocks.STONE.defaultBlockState());
                helper.runAfterDelay(30L, () -> {
                    helper.assertTrue(!vatAt(helper, ORIGIN).isFormed(),
                            "a foreign block dropped inside should unform it on the next check");
                    helper.setBlock(ORIGIN.offset(2, 1, 2), Blocks.AIR.defaultBlockState());
                    helper.runAfterDelay(30L, () -> {
                        helper.assertTrue(vatAt(helper, ORIGIN).isFormed(),
                                "clearing it out again should let the floor corner re-form it");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty12x32x12")
    public static void breakingTheWallSpillsTheFluid(GameTestHelper helper) {
        build(helper, ORIGIN, 6, 3);
        BlockPos wall = ORIGIN.offset(5, 2, 3);

        helper.runAfterDelay(5L, () -> {
            IFluidHandler handler = handlerAt(helper, wall);
            helper.assertTrue(handler != null, "the vat should form first");
            handler.fill(new FluidStack(Fluids.WATER, 7000), FluidAction.EXECUTE);

            helper.setBlock(wall, Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(5L, () -> {
                helper.assertTrue(!vatAt(helper, ORIGIN).isFormed(), "a gap in the wall should unform the vat");
                helper.assertTrue(handlerAt(helper, ORIGIN.offset(0, 1, 0)) == null,
                        "and stop exposing its fluid");
                helper.assertTrue(vatAt(helper, ORIGIN).getTank().isEmpty(), "and lose what it held");

                helper.setBlock(wall, SplittheAtom.STEEL_VAT.get().defaultBlockState());
                helper.runAfterDelay(5L, () -> {
                    SteelVatBlockEntity controller = vatAt(helper, ORIGIN);
                    helper.assertTrue(controller.isController(), "patching the wall should re-form it");
                    helper.assertTrue(controller.getTank().isEmpty(),
                            "the water should have spilled when the wall broke, reading "
                                    + controller.getTank().getFluidAmount());
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty12x32x12")
    public static void placingOnAFloorBuildsTheWallRing(GameTestHelper helper) {
        build(helper, ORIGIN, 6, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(SplittheAtom.STEEL_VAT_ITEM.get(), 64);

        placeOnTop(helper, player, stack, ORIGIN.offset(5, 0, 2));
        helper.assertTrue(stack.getCount() == 64 - 20, "a 6x6 ring is 20 blocks, " + stack.getCount() + " left");
        helper.runAfterDelay(5L, () -> {
            helper.assertTrue(vatAt(helper, ORIGIN).isController(), "the floor and first ring should form");
            placeOnTop(helper, player, stack, ORIGIN.offset(0, 1, 3));
            helper.assertTrue(stack.getCount() == 64 - 40, "a second ring should go on the formed rim, "
                    + stack.getCount() + " left");
            helper.runAfterDelay(5L, () -> {
                SteelVatBlockEntity controller = vatAt(helper, ORIGIN);
                helper.assertTrue(controller.isController() && controller.getHeight() == 3,
                        "the floor and two rings should form a vat three high");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty12x32x12")
    public static void tooFewBlocksPlacesJustOne(GameTestHelper helper) {
        build(helper, ORIGIN, 5, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(SplittheAtom.STEEL_VAT_ITEM.get(), 10);

        placeOnTop(helper, player, stack, ORIGIN.offset(0, 0, 0));
        helper.assertTrue(stack.getCount() == 9, "without 15 more in hand only the clicked block goes down");
        helper.assertTrue(!SteelVatStructure.isVat(helper.getLevel(), helper.absolutePos(ORIGIN.offset(4, 1, 4))),
                "the far corner should still be empty");
        helper.succeed();
    }

    @GameTest(template = "empty12x32x12")
    public static void placingOnTheInsideOfTheFloorBuildsNothing(GameTestHelper helper) {
        build(helper, ORIGIN, 5, 1);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(SplittheAtom.STEEL_VAT_ITEM.get(), 64);

        placeOnTop(helper, player, stack, ORIGIN.offset(2, 0, 2));
        helper.assertTrue(stack.getCount() == 63, "a block on the inner floor is not a wall");
        helper.succeed();
    }

    private static void placeOnTop(GameTestHelper helper, Player player, ItemStack stack, BlockPos relative) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos target = helper.absolutePos(relative);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(target).add(0, 0.5, 0), Direction.UP, target, false)));
    }

    private static void build(GameTestHelper helper, BlockPos origin, int width, int height) {
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    boolean rim = x == 0 || z == 0 || x == width - 1 || z == width - 1;
                    if (y == 0 || rim) {
                        helper.setBlock(origin.offset(x, y, z), SplittheAtom.STEEL_VAT.get().defaultBlockState());
                    }
                }
            }
        }
    }

    private static SteelVatBlockEntity vatAt(GameTestHelper helper, BlockPos relative) {
        return SteelVatStructure.vatAt(helper.getLevel(), helper.absolutePos(relative));
    }

    private static IFluidHandler handlerAt(GameTestHelper helper, BlockPos relative) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(relative), null);
    }
}
