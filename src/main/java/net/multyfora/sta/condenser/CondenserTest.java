package net.multyfora.sta.condenser;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class CondenserTest {

    private static void placeBox(GameTestHelper helper, BlockPos min, int width, int height, int length,
            Direction facing) {
        BlockState state = SplittheAtom.CONDENSER.get().defaultBlockState()
                .setValue(CondenserBlock.FACING, facing);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < length; z++) {
                    helper.setBlock(min.offset(x, y, z), state);
                }
            }
        }
    }

    private static CondenserBlockEntity at(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockEntity(helper.absolutePos(pos)) instanceof CondenserBlockEntity condenser
                ? condenser
                : null;
    }

    private static IFluidHandler input(GameTestHelper helper, BlockPos pos, Direction side) {
        return helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), side);
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void theSmallestCondenserForms(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 3, 2, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity condenser = at(helper, new BlockPos(0, 0, 0));
            helper.assertTrue(condenser != null && condenser.isController() && condenser.isFormed(),
                    "a 2x3x2 condenser should form with the corner block as controller");
            helper.assertTrue(condenser.getWidth() == 2 && condenser.getHeight() == 3
                    && condenser.getLength() == 2,
                    "the condenser should measure 2x3x2, reading " + condenser.getWidth() + "x"
                            + condenser.getHeight() + "x" + condenser.getLength());
            helper.succeed();
        });
    }

    @GameTest(template = "turbineplanttest", timeoutTicks = 200)
    public static void theLargestCondenserForms(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 4, 6, 4, Direction.EAST);

        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity condenser = at(helper, new BlockPos(0, 0, 0));
            helper.assertTrue(condenser != null && condenser.isController() && condenser.isFormed(),
                    "a 4x6x4 condenser should form");
            helper.assertTrue(condenser.getWidth() == 4 && condenser.getHeight() == 6
                    && condenser.getLength() == 4,
                    "the condenser should measure 4x6x4, reading " + condenser.getWidth() + "x"
                            + condenser.getHeight() + "x" + condenser.getLength());
            IFluidHandler port = input(helper, new BlockPos(3, 0, 0), Direction.EAST);
            helper.assertTrue(port != null && port.getTankCapacity(0) == 4 * 6 * 4 * CondenserBlockEntity.MB_PER_BLOCK,
                    "the buffer should scale with the volume, reading "
                            + (port == null ? "no handler" : port.getTankCapacity(0)));
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void aThreeByThreeByThreeCondenserForms(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 3, 3, 3, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity condenser = at(helper, new BlockPos(0, 0, 0));
            helper.assertTrue(condenser != null && condenser.isFormed(),
                    "a 3x3x3 condenser should form");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void aCondenserNeedsSquareFootprint(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 3, 3, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity condenser = at(helper, new BlockPos(0, 0, 0));
            helper.assertTrue(condenser != null && !condenser.isFormed(),
                    "a 2x3x3 condenser should not form because its length is not its width");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void aSingleBlockDoesNotForm(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), SplittheAtom.CONDENSER.get().defaultBlockState()
                .setValue(CondenserBlock.FACING, Direction.SOUTH));

        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity condenser = at(helper, new BlockPos(1, 1, 1));
            helper.assertTrue(condenser != null && !condenser.isFormed(),
                    "a single condenser block should not form a multiblock");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void aTwoByTwoByTwoCondenserDoesNotForm(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 2, 2, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity condenser = at(helper, new BlockPos(0, 0, 0));
            helper.assertTrue(condenser != null && !condenser.isFormed(),
                    "height 2 should be below the minimum of 3");
            helper.succeed();
        });
    }

    @GameTest(template = "turbineplanttest", timeoutTicks = 200)
    public static void anOversizedCondenserDoesNotForm(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 5, 3, 5, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            CondenserBlockEntity condenser = at(helper, new BlockPos(0, 0, 0));
            helper.assertTrue(condenser != null && !condenser.isFormed(),
                    "width 5 should be above the maximum of 4");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void steamInComesOutAsWater(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 3, 2, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            BlockPos inputPos = new BlockPos(1, 0, 1);
            BlockPos outputPos = new BlockPos(0, 0, 0);

            IFluidHandler in = input(helper, inputPos, Direction.SOUTH);
            helper.assertTrue(in != null, "the input end should expose a fluid handler");
            FluidStack steam = new FluidStack(StaFluids.STEAM.get(), 640);
            helper.assertTrue(in.fill(steam, FluidAction.SIMULATE) == 640,
                    "steam should simulate as taken at the input");
            helper.assertTrue(in.fill(steam, FluidAction.EXECUTE) == 640,
                    "steam should be accepted at the input");
            helper.assertTrue(in.drain(640, FluidAction.EXECUTE).isEmpty(),
                    "the input end should never give fluid back");
            helper.assertTrue(in.drain(new FluidStack(Fluids.WATER, 640), FluidAction.EXECUTE).isEmpty(),
                    "the input end should not give water back either");

            IFluidHandler out = input(helper, outputPos, Direction.NORTH);
            helper.assertTrue(out != null, "the output end should expose a fluid handler");
            helper.assertTrue(out.fill(new FluidStack(Fluids.WATER, 100), FluidAction.EXECUTE) == 0,
                    "the output end should refuse fluid");
            FluidStack drained = out.drain(640, FluidAction.EXECUTE);
            helper.assertTrue(drained.is(Fluids.WATER) && drained.getAmount() == 640,
                    "the output should give back the condensed water, reading " + drained);

            helper.assertTrue(input(helper, inputPos, Direction.UP) == null,
                    "faces that are not the input or output end should expose nothing");
            helper.assertTrue(input(helper, inputPos, null) == null,
                    "an unsided query should expose nothing");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void waterInComesOutAsWater(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 3, 2, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            IFluidHandler in = input(helper, new BlockPos(1, 0, 1), Direction.SOUTH);
            helper.assertTrue(in != null, "the input end should expose a fluid handler");
            helper.assertTrue(in.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE) == 1000,
                    "water should be accepted at the input");

            IFluidHandler out = input(helper, new BlockPos(0, 0, 0), Direction.NORTH);
            helper.assertTrue(out != null, "the output end should expose a fluid handler");
            FluidStack drained = out.drain(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
            helper.assertTrue(drained.is(Fluids.WATER) && drained.getAmount() == 1000,
                    "the output should give the water back, reading " + drained);
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void fillingBeyondCapacityTakesOnlyTheRoom(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 3, 2, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            IFluidHandler in = input(helper, new BlockPos(1, 0, 1), Direction.SOUTH);
            IFluidHandler out = input(helper, new BlockPos(0, 0, 0), Direction.NORTH);
            helper.assertTrue(in != null && out != null, "the condenser should expose its ports");

            FluidStack offered = new FluidStack(Fluids.WATER, 13000);
            helper.assertTrue(in.fill(offered, FluidAction.SIMULATE) == 12000,
                    "only the free room should simulate as taken");
            helper.assertTrue(in.fill(offered, FluidAction.EXECUTE) == 12000,
                    "and the executed fill should match the simulation");
            helper.assertTrue(out.getFluidInTank(0).getAmount() == 12000,
                    "the condenser should be full, reading " + out.getFluidInTank(0).getAmount());

            helper.assertTrue(out.drain(12000, FluidAction.SIMULATE).getAmount() == 12000,
                    "a full drain should simulate as taken");
            helper.assertTrue(out.drain(12000, FluidAction.EXECUTE).getAmount() == 12000,
                    "and the executed drain should match the simulation");
            helper.assertTrue(out.getFluidInTank(0).isEmpty(),
                    "the condenser should be empty after draining");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void theInputRefusesLava(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 3, 2, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            IFluidHandler in = input(helper, new BlockPos(1, 0, 1), Direction.SOUTH);
            helper.assertTrue(in != null, "the input end should expose a fluid handler");
            helper.assertTrue(in.fill(new FluidStack(Fluids.LAVA, 1000), FluidAction.EXECUTE) == 0,
                    "lava should be refused at the input");
            helper.succeed();
        });
    }

    @GameTest(template = "turbineplanttest", timeoutTicks = 200)
    public static void aStackedCondenserMerges(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 3, 2, Direction.SOUTH);
        placeBox(helper, new BlockPos(0, 3, 0), 2, 3, 2, Direction.SOUTH);

        helper.runAfterDelay(10L, () -> {
            CondenserBlockEntity condenser = at(helper, new BlockPos(0, 0, 0));
            helper.assertTrue(condenser != null && condenser.isController() && condenser.isFormed(),
                    "stacking two 2x3x2 condensers should form one 2x6x2");
            helper.assertTrue(condenser.getWidth() == 2 && condenser.getHeight() == 6
                    && condenser.getLength() == 2,
                    "the merged condenser should measure 2x6x2, reading " + condenser.getWidth() + "x"
                            + condenser.getHeight() + "x" + condenser.getLength());
            helper.succeed();
        });
    }

    @GameTest(template = "turbineplanttest", timeoutTicks = 200)
    public static void breakingACondenserSplitsIt(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 6, 2, Direction.SOUTH);
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                helper.setBlock(new BlockPos(x, 3, z), Blocks.AIR.defaultBlockState());
            }
        }

        helper.runAfterDelay(10L, () -> {
            CondenserBlockEntity lower = at(helper, new BlockPos(0, 0, 0));
            CondenserBlockEntity upper = at(helper, new BlockPos(0, 4, 0));
            helper.assertTrue(lower != null && lower.isController() && lower.isFormed(),
                    "the lower half should re-form as a 2x3x2");
            helper.assertTrue(lower.getHeight() == 3,
                    "the lower half should be 3 tall, reading " + lower.getHeight());
            helper.assertTrue(upper != null && !upper.isFormed(),
                    "the upper half is only 2 tall and should not form");
            IFluidHandler out = input(helper, new BlockPos(0, 0, 0), Direction.NORTH);
            helper.assertTrue(out != null,
                    "the re-formed lower half should expose its ports again");
            helper.succeed();
        });
    }

    @GameTest(template = "turbineplanttest", timeoutTicks = 200)
    public static void breakingTheControllerKeepsItsWater(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 3, 2, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            IFluidHandler in = input(helper, new BlockPos(1, 0, 1), Direction.SOUTH);
            helper.assertTrue(in != null && in.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE) == 1000,
                    "the condenser should take water before the controller is broken");

            helper.setBlock(new BlockPos(0, 0, 0), Blocks.AIR.defaultBlockState());
            helper.setBlock(new BlockPos(0, 0, 0), SplittheAtom.CONDENSER.get().defaultBlockState()
                    .setValue(CondenserBlock.FACING, Direction.SOUTH));

            helper.runAfterDelay(10L, () -> {
                IFluidHandler out = input(helper, new BlockPos(0, 1, 0), Direction.NORTH);
                helper.assertTrue(out != null, "the rebuilt condenser should expose its ports again");
                FluidStack drained = out.drain(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE);
                helper.assertTrue(drained.getAmount() == 1000,
                        "the water held by the broken controller should survive, reading " + drained);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void aCondenserSurvivesSaveAndLoad(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 3, 2, Direction.SOUTH);

        helper.runAfterDelay(5L, () -> {
            IFluidHandler in = input(helper, new BlockPos(1, 0, 1), Direction.SOUTH);
            helper.assertTrue(in != null && in.fill(new FluidStack(StaFluids.STEAM.get(), 640),
                    FluidAction.EXECUTE) == 640, "the condenser should take steam before saving");

            CondenserBlockEntity condenser = at(helper, new BlockPos(0, 0, 0));
            CompoundTag tag = condenser.saveWithFullMetadata(helper.getLevel().registryAccess());
            CondenserBlockEntity loaded = SplittheAtom.CONDENSER_ENTITY.get()
                    .create(new BlockPos(0, 0, 0), helper.getBlockState(new BlockPos(0, 0, 0)));
            helper.assertTrue(loaded != null, "a fresh condenser block entity should be creatable");
            loaded.loadWithComponents(tag, helper.getLevel().registryAccess());

            helper.assertTrue(loaded.isController() && loaded.isFormed(),
                    "the loaded condenser should remember its shape");
            helper.assertTrue(loaded.getWidth() == 2 && loaded.getHeight() == 3 && loaded.getLength() == 2,
                    "the loaded condenser should measure 2x3x2, reading " + loaded.getWidth() + "x"
                            + loaded.getHeight() + "x" + loaded.getLength());
            helper.assertTrue(loaded.getStoredWater() == 640,
                    "the loaded condenser should remember its water, reading " + loaded.getStoredWater());
            helper.assertTrue(loaded.getBufferCapacity() == 2 * 3 * 2 * CondenserBlockEntity.MB_PER_BLOCK,
                    "the loaded condenser should remember its buffer size, reading "
                            + loaded.getBufferCapacity());
            helper.succeed();
        });
    }

    @GameTest(template = "turbineplanttest", timeoutTicks = 400)
    public static void aSplitCondenserKeepsItsSurvivingBuffer(GameTestHelper helper) {
        placeBox(helper, new BlockPos(0, 0, 0), 2, 6, 2, Direction.SOUTH);

        helper.runAfterDelay(10L, () -> {
            IFluidHandler in = input(helper, new BlockPos(0, 5, 1), Direction.SOUTH);
            int capacity = in == null ? 0 : in.getTankCapacity(0);
            helper.assertTrue(capacity == 2 * 6 * 2 * CondenserBlockEntity.MB_PER_BLOCK,
                    "the big condenser should hold 24000 mB, reading " + capacity);
            helper.assertTrue(in.fill(new FluidStack(Fluids.WATER, capacity), FluidAction.EXECUTE) == capacity,
                    "the big condenser should fill completely");

            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) {
                    helper.setBlock(new BlockPos(x, 3, z), Blocks.AIR.defaultBlockState());
                }
            }

            helper.runAfterDelay(10L, () -> {
                IFluidHandler lowerOut = input(helper, new BlockPos(0, 1, 0), Direction.NORTH);
                IFluidHandler lowerIn = input(helper, new BlockPos(0, 2, 1), Direction.SOUTH);
                helper.assertTrue(lowerOut != null && lowerIn != null,
                        "the lower half should re-form with its ports");
                helper.assertTrue(lowerOut.getTankCapacity(0) == 12000,
                        "the lower half should hold 12000 mB, reading " + lowerOut.getTankCapacity(0));
                FluidStack lowerShare = lowerOut.drain(new FluidStack(Fluids.WATER, 12000),
                        FluidAction.EXECUTE);
                helper.assertTrue(lowerShare.getAmount() == 12000,
                        "the lower half should keep all twelve of its blocks' shares, reading " + lowerShare);
                helper.assertTrue(lowerIn.fill(new FluidStack(Fluids.WATER, 12000),
                        FluidAction.EXECUTE) == 12000, "the lower half should refill completely");

                for (int x = 0; x < 2; x++) {
                    for (int z = 0; z < 2; z++) {
                        helper.setBlock(new BlockPos(x, 3, z), SplittheAtom.CONDENSER.get().defaultBlockState()
                                .setValue(CondenserBlock.FACING, Direction.SOUTH));
                    }
                }

                helper.runAfterDelay(10L, () -> {
                    IFluidHandler merged = input(helper, new BlockPos(0, 5, 0), Direction.NORTH);
                    helper.assertTrue(merged != null, "the rebuilt condenser should expose its ports");
                    FluidStack whole = merged.drain(new FluidStack(Fluids.WATER, 24000), FluidAction.EXECUTE);
                    helper.assertTrue(whole.getAmount() == 20000,
                            "the twenty surviving blocks should keep their 20000 mB, reading " + whole);
                    helper.succeed();
                });
            });
        });
    }
}
