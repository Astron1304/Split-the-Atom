package net.multyfora.sta.centrifuge;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlock;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.foundation.recipe.RecipeApplier;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.fuel.Enrichment;
import net.multyfora.sta.fuel.FuelRodBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(SplittheAtom.MODID)
public class UraniumProcessingTest {

    private static final BlockPos MOTOR = new BlockPos(1, 1, 1);
    private static final BlockPos CENTRIFUGE = MOTOR.above();

    @GameTest(template = "empty3x3x4")
    public static void enrichmentReachesReactorGradeInAFewPasses(GameTestHelper helper) {
        float enrichment = Enrichment.NATURAL;
        int passes = 0;
        while (enrichment < 3.0F) {
            enrichment = CentrifugeTuning.enrich(enrichment);
            passes++;
        }
        helper.assertTrue(passes >= 4 && passes <= 7,
                "reactor grade should take a handful of passes, took " + passes);
        for (int i = 0; i < 100; i++) {
            enrichment = CentrifugeTuning.enrich(enrichment);
        }
        helper.assertTrue(enrichment == CentrifugeTuning.MAX_ENRICHMENT,
                "the cascade should top out at the cap, reading " + enrichment);
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void yellowcakeAndFluorideComeOutAsHexafluorideAndWaste(GameTestHelper helper) {
        IItemHandler centrifuge = poweredCentrifuge(helper, 256);

        helper.assertTrue(centrifuge.insertItem(0, new ItemStack(Items.DIRT), true).getCount() == 1,
                "the centrifuge should turn away anything that isn't one of its inputs");
        insert(centrifuge, new ItemStack(SplittheAtom.YELLOWCAKE.get()));
        insert(centrifuge, new ItemStack(SplittheAtom.FLUORIDE.get()));
        helper.assertTrue(centrifuge.extractItem(BasicCentrifugeBlockEntity.YELLOWCAKE, 1, true).isEmpty(),
                "automation should not be able to pull the inputs back out");

        helper.succeedWhen(() -> {
            ItemStack product = centrifuge.getStackInSlot(BasicCentrifugeBlockEntity.PRODUCT);
            helper.assertTrue(product.is(SplittheAtom.URANIUM_HEXAFLUORIDE.get()),
                    "expected hexafluoride in the product slot, reading " + product);
            helper.assertTrue(Math.abs(Enrichment.get(product) - CentrifugeTuning.firstPass()) < 0.01F,
                    "first pass should be enriched one step, reading " + Enrichment.get(product));
            ItemStack waste = centrifuge.getStackInSlot(BasicCentrifugeBlockEntity.WASTE);
            helper.assertTrue(waste.is(SplittheAtom.NUCLEAR_WASTE.get()) && waste.getCount() >= CentrifugeTuning.MIN_WASTE
                    && waste.getCount() <= CentrifugeTuning.MAX_WASTE, "one operation should leave 3 to 15 waste, left "
                    + waste);
            helper.assertTrue(!centrifuge.extractItem(BasicCentrifugeBlockEntity.PRODUCT, 1, true).isEmpty(),
                    "automation should be able to pull the product");
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void aCogwheelBesideItDrivesIt(GameTestHelper helper) {
        BlockPos cog = CENTRIFUGE.east();
        helper.setBlock(cog.below(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.UP));
        helper.setBlock(cog, AllBlocks.COGWHEEL.getDefaultState()
                .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Y));
        helper.setBlock(CENTRIFUGE, SplittheAtom.BASIC_CENTRIFUGE.get().defaultBlockState());
        setSpeed(helper, cog.below(), 256);
        IItemHandler centrifuge = handler(helper, CENTRIFUGE);
        insert(centrifuge, new ItemStack(SplittheAtom.YELLOWCAKE.get()));
        insert(centrifuge, new ItemStack(SplittheAtom.FLUORIDE.get()));

        helper.succeedWhen(() -> {
            BasicCentrifugeBlockEntity entity = (BasicCentrifugeBlockEntity) helper.getBlockEntity(CENTRIFUGE);
            helper.assertTrue(Math.abs(entity.getSpeed()) >= CentrifugeTuning.MIN_SPEED,
                    "the cog beside it should be turning it, reading " + entity.getSpeed() + " rpm");
            helper.assertTrue(!centrifuge.getStackInSlot(BasicCentrifugeBlockEntity.PRODUCT).isEmpty(),
                    "and turning it fast enough to finish an operation");
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void hexafluorideFedBackIsEnrichedFurther(GameTestHelper helper) {
        IItemHandler centrifuge = poweredCentrifuge(helper, 256);
        ItemStack feed = new ItemStack(SplittheAtom.URANIUM_HEXAFLUORIDE.get(), CentrifugeTuning.FEED_PER_PASS);
        Enrichment.set(feed, 2.0F);
        insert(centrifuge, feed);

        helper.succeedWhen(() -> {
            ItemStack product = centrifuge.getStackInSlot(BasicCentrifugeBlockEntity.PRODUCT);
            helper.assertTrue(product.getCount() == 1, "two feed should make one richer, reading " + product);
            helper.assertTrue(Math.abs(Enrichment.get(product) - CentrifugeTuning.enrich(2.0F)) < 0.01F,
                    "expected " + CentrifugeTuning.enrich(2.0F) + "%, reading " + Enrichment.get(product));
            helper.assertTrue(centrifuge.getStackInSlot(BasicCentrifugeBlockEntity.FEED).isEmpty(),
                    "the feed should be used up");
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void nothingHappensWithTheLidOpenOrTooSlow(GameTestHelper helper) {
        IItemHandler slow = poweredCentrifuge(helper, 16);
        insert(slow, new ItemStack(SplittheAtom.YELLOWCAKE.get()));
        insert(slow, new ItemStack(SplittheAtom.FLUORIDE.get()));

        BlockPos open = new BlockPos(2, 2, 2);
        helper.setBlock(open.below(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.UP));
        helper.setBlock(open, SplittheAtom.BASIC_CENTRIFUGE.get().defaultBlockState()
                .setValue(BasicCentrifugeBlock.OPEN, true));
        setSpeed(helper, open.below(), 256);
        IItemHandler lidOpen = handler(helper, open);
        insert(lidOpen, new ItemStack(SplittheAtom.YELLOWCAKE.get()));
        insert(lidOpen, new ItemStack(SplittheAtom.FLUORIDE.get()));

        helper.runAfterDelay(120L, () -> {
            helper.assertTrue(slow.getStackInSlot(BasicCentrifugeBlockEntity.PRODUCT).isEmpty(),
                    "16 rpm is under the minimum, nothing should have come out");
            helper.assertTrue(lidOpen.getStackInSlot(BasicCentrifugeBlockEntity.PRODUCT).isEmpty(),
                    "an open lid should keep it from running");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 400)
    public static void aTurnedCentrifugeStillRunsAndFacesItsSeamOutward(GameTestHelper helper) {
        BlockPos turned = new BlockPos(2, 2, 2);
        helper.setBlock(turned.below(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.UP));
        helper.setBlock(turned, SplittheAtom.BASIC_CENTRIFUGE.get().defaultBlockState()
                .setValue(BasicCentrifugeBlock.FACING, Direction.EAST));
        setSpeed(helper, turned.below(), 256);
        IItemHandler centrifuge = handler(helper, turned);
        insert(centrifuge, new ItemStack(SplittheAtom.YELLOWCAKE.get()));
        insert(centrifuge, new ItemStack(SplittheAtom.FLUORIDE.get()));

        Vec3 seam = BasicCentrifugeBlock.orientPoint(new Vec3(0.5D, 0.0D, 2.0D / 16.0D), Direction.EAST);
        helper.assertTrue(Math.abs(seam.x - 14.0D / 16.0D) < 1.0E-6 && Math.abs(seam.z - 0.5D) < 1.0E-6,
                "the front seam should move to the east edge, reading " + seam);
        Vec3 normal = BasicCentrifugeBlock.orient(new Vec3(0.0D, 0.0D, -1.0D), Direction.WEST);
        helper.assertTrue(normal.x == -1.0D && normal.z == 0.0D,
                "a west-facing front should blow west, reading " + normal);

        helper.succeedWhen(() -> helper.assertTrue(
                !centrifuge.getStackInSlot(BasicCentrifugeBlockEntity.PRODUCT).isEmpty(),
                "an east-facing centrifuge should still spin up and produce"));
    }

    @GameTest(template = "empty3x3x4")
    public static void crushingAndPressingKeepTheEnrichment(GameTestHelper helper) throws Exception {
        ItemStack hexafluoride = new ItemStack(SplittheAtom.URANIUM_HEXAFLUORIDE.get(), 3);
        Enrichment.set(hexafluoride, 4.2F);

        helper.setBlock(MOTOR, AllBlocks.CRUSHING_WHEEL_CONTROLLER.getDefaultState());
        CrushingWheelControllerBlockEntity crusher =
                (CrushingWheelControllerBlockEntity) helper.getBlockEntity(MOTOR);
        crusher.inventory.setStackInSlot(0, hexafluoride.copy());
        Method applyRecipe = CrushingWheelControllerBlockEntity.class.getDeclaredMethod("applyRecipe");
        applyRecipe.setAccessible(true);
        applyRecipe.invoke(crusher);
        ItemStack powder = crusher.inventory.getStackInSlot(1);
        helper.assertTrue(powder.is(SplittheAtom.URANIUM_OXIDE_POWDER.get()) && powder.getCount() == 3,
                "crushing wheels should turn hexafluoride into oxide powder, reading " + powder);
        helper.assertTrue(Enrichment.get(powder) == 4.2F,
                "the powder should keep 4.2%, reading " + Enrichment.get(powder));

        Recipe<?> pressing = recipe(helper, "pressing/fuel_pellet");
        helper.assertTrue(pressing instanceof PressingRecipe, "the pellet press recipe should load");
        List<ItemStack> pellets = RecipeApplier.applyRecipeOn(helper.getLevel(), powder, pressing, true);
        helper.assertTrue(pellets.size() == 1 && pellets.get(0).is(SplittheAtom.FUEL_PELLET.get())
                && pellets.get(0).getCount() == 3, "pressing should make three pellets, reading " + pellets);
        helper.assertTrue(Enrichment.get(pellets.get(0)) == 4.2F,
                "the pellets should keep 4.2%, reading " + Enrichment.get(pellets.get(0)));
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void fuelRodAveragesItsPelletsAndKeepsItWhenPlaced(GameTestHelper helper) {
        CraftingRecipe recipe = (CraftingRecipe) recipe(helper, "fuel_rod");
        List<ItemStack> grid = new ArrayList<>();
        float[] pellets = {3.0F, 4.0F, 5.0F};
        for (float enrichment : pellets) {
            ItemStack pellet = new ItemStack(SplittheAtom.FUEL_PELLET.get());
            Enrichment.set(pellet, enrichment);
            grid.add(new ItemStack(SplittheAtom.ZIRCONIUM_INGOT.get()));
            grid.add(pellet);
            grid.add(new ItemStack(SplittheAtom.ZIRCONIUM_INGOT.get()));
        }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        helper.assertTrue(recipe.matches(input, helper.getLevel()), "zuz three times should make a rod");
        ItemStack rod = recipe.assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(rod.is(SplittheAtom.FUEL_ROD_ITEM.get()), "expected a fuel rod, reading " + rod);
        helper.assertTrue(Enrichment.get(rod) == 4.0F, "expected the 4% average, reading " + Enrichment.get(rod));

        helper.setBlock(MOTOR, SplittheAtom.FUEL_ROD.get().defaultBlockState());
        FuelRodBlockEntity placed = (FuelRodBlockEntity) helper.getBlockEntity(MOTOR);
        placed.applyComponentsFromItemStack(rod);
        BlockPos absolute = helper.absolutePos(MOTOR);
        List<ItemStack> drops = Block.getDrops(helper.getLevel().getBlockState(absolute), helper.getLevel(),
                absolute, placed);
        helper.assertTrue(drops.size() == 1 && Enrichment.get(drops.get(0)) == 4.0F,
                "a broken rod should drop with its 4% intact, reading " + drops);
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4", timeoutTicks = 400)
    public static void aMixerTurnsCrushedOreAndWaterIntoSolution(GameTestHelper helper) {
        BlockPos basinPos = new BlockPos(1, 1, 1);
        helper.setBlock(basinPos, AllBlocks.BASIN.getDefaultState());
        BasinBlockEntity basin = (BasinBlockEntity) helper.getBlockEntity(basinPos);
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(basinPos), null);
        IFluidHandler fluids = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                helper.absolutePos(basinPos), null);
        insert(items, new ItemStack(SplittheAtom.CRUSHED_URANIUM_ORE.get(), 4));
        fluids.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);

        Recipe<?> mixing = recipe(helper, "mixing/uranium_solution");
        helper.assertTrue(mixing instanceof MixingRecipe, "expected a mixing recipe, got " + mixing);
        helper.assertTrue(BasinRecipe.match(basin, mixing), "the basin contents should match the recipe");

        BlockPos mixer = basinPos.above(2);
        helper.setBlock(mixer, AllBlocks.MECHANICAL_MIXER.getDefaultState());
        helper.setBlock(mixer.east(), AllBlocks.COGWHEEL.getDefaultState()
                .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Y));
        helper.setBlock(mixer.east().below(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.UP));
        setSpeed(helper, mixer.east().below(), 128);

        helper.succeedWhen(() -> {
            boolean made = false;
            for (int tank = 0; tank < fluids.getTanks(); tank++) {
                made |= fluids.getFluidInTank(tank).is(StaFluids.URANIUM_SOLUTION.get());
            }
            helper.assertTrue(made, "no uranium solution yet; mixer at "
                    + ((KineticBlockEntity) helper.getBlockEntity(mixer)).getSpeed() + " rpm");
        });
    }

    @GameTest(template = "empty12x32x12", timeoutTicks = 12000)
    public static void theFactoryTurnsOreIntoPellets(GameTestHelper helper) {
        int stages = UraniumFactoryDemo.DEFAULT_STAGES;
        UraniumFactoryDemo.Layout factory =
                UraniumFactoryDemo.build(helper.getLevel(), helper.absolutePos(new BlockPos(0, 1, 0)), stages);

        helper.succeedWhen(() -> {
            IItemHandler chest = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                    factory.pelletChest(), Direction.UP);
            ItemStack pellets = chest == null ? ItemStack.EMPTY : chest.getStackInSlot(0);
            helper.assertTrue(pellets.is(SplittheAtom.FUEL_PELLET.get()),
                    "no pellets yet; line state: " + describe(helper, factory));
            helper.assertTrue(Math.abs(Enrichment.get(pellets) - UraniumFactoryDemo.productEnrichment(stages)) < 0.01F,
                    "pellets came out at " + Enrichment.get(pellets) + "%");
        });
    }

    private static String describe(GameTestHelper helper, UraniumFactoryDemo.Layout factory) {
        StringBuilder state = new StringBuilder();
        factory.checkpoints().forEach((name, pos) -> {
            state.append("\n  ").append(name).append(": ")
                    .append(BuiltInRegistries.BLOCK.getKey(helper.getLevel().getBlockState(pos).getBlock()).getPath());
            IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
            if (items != null) {
                for (int slot = 0; slot < items.getSlots(); slot++) {
                    ItemStack stack = items.getStackInSlot(slot);
                    if (!stack.isEmpty()) {
                        state.append(' ').append(stack.getCount()).append('x')
                                .append(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
                    }
                }
            }
            IFluidHandler fluids = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
            if (fluids != null) {
                for (int tank = 0; tank < fluids.getTanks(); tank++) {
                    FluidStack fluid = fluids.getFluidInTank(tank);
                    if (!fluid.isEmpty()) {
                        state.append(' ').append(fluid.getAmount()).append("mB ")
                                .append(BuiltInRegistries.FLUID.getKey(fluid.getFluid()).getPath());
                    }
                }
            }
            if (helper.getLevel().getBlockEntity(pos) instanceof KineticBlockEntity kinetic) {
                state.append(" @").append(kinetic.getSpeed()).append("rpm");
            }
            if (AllBlocks.CRUSHING_WHEEL_CONTROLLER.has(helper.getLevel().getBlockState(pos))) {
                state.append(" facing ").append(helper.getLevel().getBlockState(pos).getValue(CrushingWheelControllerBlock.FACING))
                        .append(helper.getLevel().getBlockState(pos).getValue(CrushingWheelControllerBlock.VALID) ? " valid" : " invalid");
            }
        });
        return state.toString();
    }

    private static IItemHandler poweredCentrifuge(GameTestHelper helper, int rpm) {
        helper.setBlock(MOTOR, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.UP));
        helper.setBlock(CENTRIFUGE, SplittheAtom.BASIC_CENTRIFUGE.get().defaultBlockState());
        setSpeed(helper, MOTOR, rpm);
        return handler(helper, CENTRIFUGE);
    }

    private static void setSpeed(GameTestHelper helper, BlockPos motor, int rpm) {
        ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(rpm);
    }

    private static IItemHandler handler(GameTestHelper helper, BlockPos relative) {
        IItemHandler handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(relative), Direction.NORTH);
        helper.assertTrue(handler != null, "the centrifuge should expose an item handler");
        return handler;
    }

    private static void insert(IItemHandler handler, ItemStack stack) {
        for (int slot = 0; slot < handler.getSlots() && !stack.isEmpty(); slot++) {
            stack = handler.insertItem(slot, stack, false);
        }
    }

    private static Recipe<?> recipe(GameTestHelper helper, String path) {
        return helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, path))
                .map(holder -> (Recipe<?>) holder.value())
                .orElseThrow(() -> new IllegalStateException("missing recipe sta:" + path));
    }
}
