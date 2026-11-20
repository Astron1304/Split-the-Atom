package net.multyfora.sta.bomb;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.fuel.Enrichment;
import net.multyfora.sta.nuke.NukeEffects;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class NuclearBombTest {

    private static final String TEMPLATE = "empty16x32x16";
    private static final BlockPos MASTER = new BlockPos(7, 6, 7);

    private static BlockState bomb(Block block, Direction facing) {
        return block.defaultBlockState().setValue(NuclearBombBlock.FACING, facing);
    }

    private static NuclearBombBlockEntity entity(GameTestHelper helper, BlockPos relative) {
        return (NuclearBombBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(relative));
    }

    private static long parts(GameTestHelper helper, NuclearBombTier tier, Direction facing, BlockPos master) {
        BlockPos absolute = helper.absolutePos(master);
        return tier.cells().stream()
                .filter(c -> helper.getLevel().getBlockState(tier.world(absolute, c[0], c[1], c[2], facing))
                        .getBlock() instanceof NuclearBombPartBlock)
                .count();
    }

    @GameTest(template = TEMPLATE)
    public static void everyCellLeadsBackToTheMaster(GameTestHelper helper) {
        for (NuclearBombTier tier : List.of(NuclearBombTier.MEDIUM, NuclearBombTier.LARGE,
                NuclearBombTier.MEDIUM_STAND, NuclearBombTier.LARGE_STAND)) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (int[] c : tier.cells()) {
                    int index = tier.cellIndex(c[0], c[1], c[2]);
                    BlockPos cell = tier.world(MASTER, c[0], c[1], c[2], facing);
                    helper.assertTrue(tier.masterOf(cell, index, facing).equals(MASTER),
                            tier + " cell " + index + " lost the master facing " + facing);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void aBombBuildsItsCellsAndBreaksAsOne(GameTestHelper helper) {
        Direction facing = Direction.EAST;
        NuclearBombTier tier = NuclearBombTier.MEDIUM;
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), facing));
        helper.assertTrue(parts(helper, tier, facing, MASTER) == tier.cells().size(),
                "only " + parts(helper, tier, facing, MASTER) + " of " + tier.cells().size() + " cells were built");
        int[] c = tier.cells().get(0);
        helper.getLevel().destroyBlock(tier.world(helper.absolutePos(MASTER), c[0], c[1], c[2], facing), false);
        helper.assertBlockNotPresent(SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), MASTER);
        helper.assertTrue(parts(helper, tier, facing, MASTER) == 0, "breaking one cell should take the rest with it");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void aBombLandsInItsStandFacingTheSameWay(GameTestHelper helper) {
        NuclearBombTier stand = NuclearBombTier.MEDIUM_STAND;
        Direction facing = Direction.EAST;
        BlockPos standMaster = new BlockPos(7, 2, 7);
        helper.setBlock(standMaster, SplittheAtom.NUCLEAR_BOMB_STAND_MEDIUM.get().defaultBlockState()
                .setValue(NuclearBombFootprintBlock.FACING, facing));
        helper.assertTrue(parts(helper, stand, facing, standMaster) == stand.cells().size(), "the stand should build");

        int[] corner = stand.cells().get(0);
        BlockPos clicked = stand.world(helper.absolutePos(standMaster), corner[0], corner[1], corner[2], facing);
        ItemStack stack = new ItemStack(SplittheAtom.NUCLEAR_BOMB_MEDIUM_ITEM.get());
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(clicked).add(0.0D, 0.5D, 0.0D), Direction.UP, clicked, false);
        InteractionResult result = SplittheAtom.NUCLEAR_BOMB_MEDIUM_ITEM.get()
                .place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit));
        helper.assertTrue(result.consumesAction(), "placing on the stand gave " + result);

        BlockPos bombMaster = standMaster.above(NuclearBombTier.MEDIUM.liftOnStand());
        helper.assertBlockPresent(SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), bombMaster);
        helper.assertTrue(helper.getBlockState(bombMaster).getValue(NuclearBombFootprintBlock.FACING) == facing,
                "the bomb should line up with its stand");

        helper.setBlock(bombMaster, Blocks.AIR);
        helper.assertBlockPresent(SplittheAtom.NUCLEAR_BOMB_STAND_MEDIUM.get(), standMaster);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void aBombStandsAloneWithoutAStand(GameTestHelper helper) {
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_LARGE.get(), Direction.SOUTH));
        NuclearBombTier tier = NuclearBombTier.LARGE;
        helper.assertTrue(parts(helper, tier, Direction.SOUTH, MASTER) == tier.cells().size(),
                "a bomb should need nothing under it");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void redstoneOnAnyCellLightsTheFuse(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        NuclearBombTier tier = NuclearBombTier.MEDIUM;
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), facing));
        helper.assertTrue(!entity(helper, MASTER).armed(), "a fresh bomb should be safe");
        helper.setBlock(MASTER.offset(-3, -1, 1), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(2, () -> {
            NuclearBombBlockEntity bomb = entity(helper, MASTER);
            helper.assertTrue(bomb.armed(), "a signal at the far end should light the fuse");
            helper.assertTrue(helper.getBlockState(MASTER).getValue(NuclearBombBlock.ARMED), "the state should show armed");
            bomb.disarm(null);
            helper.assertTrue(!bomb.armed(), "a wrench should pull the fuse");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 260)
    public static void theFuseBurnsDownToADetonation(GameTestHelper helper) {
        NuclearBombTier tier = NuclearBombTier.SMALL;
        int before = NukeEffects.active().size();
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), Direction.SOUTH));
        helper.setBlock(MASTER.above(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            helper.assertTrue(NukeEffects.active().size() > before, "still burning");
            float power = NukeEffects.active().stream().reduce((a, b) -> b).orElseThrow().power();
            NukeEffects.clearAll(helper.getLevel().getServer());
            helper.assertBlockNotPresent(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), MASTER);
            helper.assertTrue(power == tier.power(), "yield was " + power);
        });
    }

    @GameTest(template = TEMPLATE)
    public static void biggerBombsHitHarder(GameTestHelper helper) {
        helper.assertTrue(NuclearBombTier.SMALL.power() < NuclearBombTier.MEDIUM.power()
                && NuclearBombTier.MEDIUM.power() < NuclearBombTier.LARGE.power(), "each size should outdo the last");
        helper.assertTrue(NuclearBombTier.SMALL.cells().isEmpty(), "the small bomb should be a single block");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void enrichmentSetsTheYield(GameTestHelper helper) {
        NuclearBombTier tier = NuclearBombTier.LARGE;
        helper.assertTrue(tier.power(NuclearBombTier.FULL_YIELD_ENRICHMENT) == tier.power(),
                "weapons grade should give the full yield");
        helper.assertTrue(tier.power(NuclearBombTier.FULL_YIELD_ENRICHMENT / 2.0F) == tier.power() / 2.0F,
                "half the enrichment should give half the yield");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void theBombAveragesItsPellets(GameTestHelper helper) throws ClassNotFoundException {
        Class.forName("com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks");
        Class.forName("com.simibubi.create.content.fluids.spout.FillingBySpout");
        ShapedRecipe recipe = (ShapedRecipe) helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "mechanical_crafting/nuclear_bomb_large"))
                .map(holder -> (CraftingRecipe) holder.value()).orElseThrow();
        List<ItemStack> grid = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            ItemStack stack = ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copy();
            if (stack.is(SplittheAtom.URANIUM_PIT.get())) {
                tag(stack, 90.0F, 3);
            } else if (stack.is(SplittheAtom.FUSION_SECONDARY.get())) {
                tag(stack, 60.0F, 2);
            } else if (stack.is(SplittheAtom.NUCLEAR_BOMB_MEDIUM_ITEM.get())) {
                tag(stack, 30.0F, 6);
            }
            grid.add(stack);
        }
        CraftingInput input = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), grid);
        ItemStack bomb = recipe.assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(Math.abs(Enrichment.get(bomb) - 60.0F) < 0.01F,
                "expected the 60% pellet average, reading " + Enrichment.get(bomb));
        helper.assertTrue(Enrichment.pellets(bomb) == 18, "expected 18 pellets, reading " + Enrichment.pellets(bomb));
        helper.succeed();
    }

    private static void tag(ItemStack stack, float percent, int pellets) {
        Enrichment.set(stack, percent);
        stack.set(Enrichment.PELLETS.get(), pellets);
    }

    @GameTest(template = TEMPLATE)
    public static void aBombDropsItselfOnce(GameTestHelper helper) {
        BlockState state = bomb(SplittheAtom.NUCLEAR_BOMB_LARGE.get(), Direction.NORTH);
        List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), helper.absolutePos(MASTER), null, null,
                new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(SplittheAtom.NUCLEAR_BOMB_LARGE_ITEM.get()),
                "dropped " + drops);
        helper.assertTrue(Block.getDrops(SplittheAtom.NUCLEAR_BOMB_PART.get().defaultBlockState(), helper.getLevel(),
                helper.absolutePos(MASTER), null, null, new ItemStack(Items.IRON_PICKAXE)).isEmpty(),
                "a part should drop nothing of its own");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void everyStepOfTheRecipeTreeLoaded(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String id : List.of(
                "compacting/depleted_uranium_tamper", "mixing/high_explosive",
                "sequenced_assembly/explosive_lens", "sequenced_assembly/neutron_initiator",
                "sequenced_assembly/firing_set", "sequenced_assembly/uranium_pit",
                "sequenced_assembly/fusion_secondary", "mechanical_crafting/nuclear_bomb_small",
                "mechanical_crafting/nuclear_bomb_medium", "mechanical_crafting/nuclear_bomb_large",
                "nuclear_bomb_stand_small", "nuclear_bomb_stand_medium", "nuclear_bomb_stand_large")) {
            helper.assertTrue(recipes.byKey(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, id)).isPresent(),
                    id + " did not load");
        }
        helper.succeed();
    }
}
