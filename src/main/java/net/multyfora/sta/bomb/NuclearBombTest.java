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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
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

import net.multyfora.sta.nuke.Emp;
import net.neoforged.neoforge.common.CommonHooks;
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

    static java.util.Optional<NukeEffects.Burst> burstNear(Vec3 expected, double tolerance) {
        return NukeEffects.recentBursts().stream().filter(b -> b.pos().distanceTo(expected) <= tolerance).findFirst();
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
    public static void casingsAndDyesRedressTheBomb(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        NuclearBombTier tier = NuclearBombTier.MEDIUM;
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), facing));
        BlockPos master = helper.absolutePos(MASTER);
        BlockPos cell = tier.world(master, -2, 0, -1, facing);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        NuclearBombBlockEntity bomb = entity(helper, MASTER);
        helper.assertTrue(bomb.casing() == BombCasing.ANDESITE && bomb.dye() == null, "a new bomb is plain andesite");

        ItemStack brass = new ItemStack(BombCasing.BRASS.item(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, brass);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(cell), Direction.NORTH, cell, false);
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, cell, hit);
        helper.assertTrue(bomb.casing() == BombCasing.BRASS, "brass casing should take, got " + bomb.casing());
        helper.assertTrue(brass.getCount() == 1, "one casing should be used");
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, cell, hit);
        helper.assertTrue(brass.getCount() == 1, "the same casing again should do nothing");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BLACK_DYE));
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, cell, hit);
        helper.assertTrue(bomb.dye() == DyeColor.BLACK, "black dye should mark the bomb");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the dye should be used");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WET_SPONGE));
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, cell, hit);
        helper.assertTrue(bomb.dye() == null, "a wet sponge should wash the markings off");

        ItemStack steel = new ItemStack(BombCasing.STEEL.item());
        player.setItemInHand(InteractionHand.MAIN_HAND, steel);
        CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, cell, hit);
        helper.assertTrue(bomb.casing() == BombCasing.STEEL, "steel casing should replace brass");
        helper.assertTrue(player.getInventory().countItem(BombCasing.BRASS.item()) == 1, "the brass should come back");

        helper.getLevel().destroyBlock(master, false);
        helper.assertItemEntityPresent(BombCasing.STEEL.item(), MASTER, 3.0D);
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
    public static void aBombWithoutAFuseIgnoresRedstone(GameTestHelper helper) {
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), Direction.NORTH));
        helper.setBlock(MASTER.above(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(!entity(helper, MASTER).armed(), "a bomb with no fuse has nothing to light");
            helper.assertBlockPresent(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), MASTER);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void aPartCellOnlyClaimsItsOwnBlock(GameTestHelper helper) {
        for (NuclearBombTier tier : List.of(NuclearBombTier.MEDIUM, NuclearBombTier.LARGE)) {
            for (int[] c : tier.cells()) {
                var box = tier.collisionFrom(Direction.EAST, tier.cellIndex(c[0], c[1], c[2]));
                if (!box.isEmpty()) {
                    var bounds = box.bounds();
                    helper.assertTrue(bounds.minX >= 0.0D && bounds.minY >= 0.0D && bounds.minZ >= 0.0D
                            && bounds.maxX <= 1.0D && bounds.maxY <= 1.0D && bounds.maxZ <= 1.0D,
                            tier + " cell " + c[0] + "," + c[1] + "," + c[2] + " reaches outside its block");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void aFuseDropsWithTheBomb(GameTestHelper helper) {
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), Direction.NORTH));
        entity(helper, MASTER).fit(BombFuse.ALTITUDE);
        helper.getLevel().destroyBlock(helper.absolutePos(MASTER), true);
        helper.runAfterDelay(1, () -> {
            helper.assertItemEntityPresent(SplittheAtom.ALTITUDE_FUSE.get(), MASTER, 2.0D);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void anAltitudeFuseWaitsForItsArmingPulse(GameTestHelper helper) {
        Vec3 centre = Vec3.atCenterOf(helper.absolutePos(MASTER));
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), Direction.NORTH));
        NuclearBombBlockEntity bomb = entity(helper, MASTER);
        bomb.fit(BombFuse.ALTITUDE);
        bomb.setAltitude(helper.absolutePos(MASTER).getY() + 50);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(burstNear(centre, 1.0D).isEmpty(), "an unarmed altitude fuse went off");
            helper.setBlock(MASTER.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(11, () -> helper.succeedWhen(() -> {
            helper.assertTrue(burstNear(centre, 1.0D).isPresent(), "an armed altitude fuse below its height should fire");
            NukeEffects.clearAll(helper.getLevel().getServer());
            helper.assertBlockNotPresent(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), MASTER);
        }));
    }

    @GameTest(template = TEMPLATE)
    public static void aSecondPulseDisarmsAnImpactFuse(GameTestHelper helper) {
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), Direction.NORTH));
        entity(helper, MASTER).fit(BombFuse.IMPACT);
        helper.setBlock(MASTER.above(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(entity(helper, MASTER).armed(), "the first pulse should arm it");
            helper.setBlock(MASTER.above(), Blocks.AIR);
        });
        helper.runAfterDelay(4, () -> helper.setBlock(MASTER.above(), Blocks.REDSTONE_BLOCK));
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(!entity(helper, MASTER).armed(), "the second pulse should disarm it");
            entity(helper, MASTER).impact();
        });
        helper.runAfterDelay(9, () -> {
            helper.assertBlockPresent(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), MASTER);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void anArmedImpactFuseFiresOnImpact(GameTestHelper helper) {
        Vec3 centre = Vec3.atCenterOf(helper.absolutePos(MASTER));
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), Direction.NORTH));
        entity(helper, MASTER).fit(BombFuse.IMPACT);
        helper.setBlock(MASTER.above(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(2, () -> {
            entity(helper, MASTER).impact();
            helper.succeedWhen(() -> {
                helper.assertTrue(burstNear(centre, 1.0D).isPresent(), "the impact fuse should fire");
                NukeEffects.clearAll(helper.getLevel().getServer());
            });
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 100)
    public static void theBlastKillsTheDragonInOneShot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        Vec3 centre = Vec3.atCenterOf(helper.absolutePos(MASTER));
        dragon.moveTo(centre.x, centre.y + 3.0D, centre.z, 0.0F, 0.0F);
        dragon.setNoAi(true);
        level.addFreshEntity(dragon);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, MASTER.offset(7, 0, 0));
        zombie.setNoAi(true);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        zombie.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        NukeEffects.detonate(level, centre, 0.1F, false);
        helper.succeedWhen(() -> {
            helper.assertTrue(dragon.isDeadOrDying()
                    || dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.DYING,
                    "the dragon should die in one blast, health " + dragon.getHealth());
            helper.assertTrue(!zombie.isAlive(), "netherite should not save a zombie");
            NukeEffects.clearAll(level.getServer());
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void theEmpFlickersRedstoneAndSettles(GameTestHelper helper) {
        BlockPos torch = MASTER.offset(3, 0, 0);
        helper.setBlock(torch, Blocks.REDSTONE_BLOCK);
        BlockPos absolute = helper.absolutePos(torch);
        Emp.Pulse pulse = Emp.pulse(helper.getLevel(), Vec3.atCenterOf(helper.absolutePos(MASTER)), 6.0D);
        helper.assertTrue(Emp.strength(helper.getLevel(), absolute) > 0.5D, "the pulse should be strong this close");
        boolean[] flickered = {false};
        helper.onEachTick(() -> flickered[0] |= helper.getLevel().getBlockState(absolute)
                .getSignal(helper.getLevel(), absolute, Direction.UP) == 0);
        helper.runAfterDelay(80, () -> {
            Emp.end(helper.getLevel().getServer(), pulse);
            helper.assertTrue(flickered[0], "a redstone block inside the pulse never dropped out");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void theFuseSlidersSetTimeAndHeight(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), Direction.EAST));
        NuclearBombBlockEntity bomb = entity(helper, MASTER);
        FuseValueBehaviour slider = (FuseValueBehaviour) bomb.getBehaviour(FuseValueBehaviour.TYPE);
        helper.assertTrue(!slider.isActive(), "a bomb without a fuse has nothing to set");
        bomb.fit(BombFuse.TIMED);
        helper.assertTrue(slider.isActive(), "a timed fuse should offer its slider");
        var board = slider.createBoard(player, null);
        helper.assertTrue(board.maxValue() == FuseValueBehaviour.MAX_SECONDS && board.rows().size() == 1,
                "the timer board should run to 60 s on one row");
        slider.setValueSettings(player, new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour
                .ValueSettings(0, 0), false);
        helper.assertTrue(bomb.timerSeconds() == 1, "the timer should not go below 1 s, read " + bomb.timerSeconds());
        slider.setValueSettings(player, new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour
                .ValueSettings(0, 37), false);
        helper.assertTrue(bomb.timerSeconds() == 37 && slider.getValueSettings().value() == 37, "the timer should read 37 s");

        var slot = slider.getSlotPositioning().getLocalOffset(helper.getLevel(), bomb.getBlockPos(), bomb.getBlockState());
        float[] s = NuclearBombFittings.fuse(NuclearBombTier.MEDIUM, BombFuse.TIMED).slot();
        Vec3 expected = FuseValueBehaviour.turn(new Vec3(s[0] / 16.0D, s[1] / 16.0D, s[2] / 16.0D), Direction.EAST)
                .add(0.5D, 0.5D, 0.5D);
        helper.assertTrue(slot.distanceTo(expected) < 0.1D, "the value box should sit on the gauge, " + slot + " vs " + expected);
        helper.assertTrue(slider.testHit(Vec3.atLowerCornerOf(bomb.getBlockPos()).add(slot)), "the gauge should take a click");
        Vec3 gaugeCell = Vec3.atLowerCornerOf(bomb.getBlockPos()).add(slot);
        helper.assertTrue(NuclearBombBlock.bombAt(helper.getLevel(), BlockPos.containing(gaugeCell.add(
                Vec3.atLowerCornerOf(Direction.EAST.getNormal()).scale(-0.2D)))) == bomb,
                "the cell behind the gauge should lead back to this bomb");

        bomb.fit(BombFuse.ALTITUDE);
        int floor = helper.getLevel().getMinBuildHeight();
        board = slider.createBoard(player, null);
        int rows = (helper.getLevel().getMaxBuildHeight() - floor + 99) / 100;
        helper.assertTrue(board.rows().size() == rows && board.maxValue() == 99, "the height board should have " + rows
                + " rows of 100, has " + board.rows().size());
        slider.setValueSettings(player, new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour
                .ValueSettings(2, 37), false);
        helper.assertTrue(bomb.altitude() == floor + 237, "row 2, value 37 should be Y " + (floor + 237) + ", read "
                + bomb.altitude());
        var back = slider.getValueSettings();
        helper.assertTrue(back.row() == 2 && back.value() == 37, "the height should read back as row 2, 37");

        slider.setValueSettings(player, new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour
                .ValueSettings(0, 0), false);
        helper.assertTrue(bomb.altitude() == floor, "the height should go down to the bottom of the world");
        bomb.redstone(true);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(bomb.armed() && !slider.isActive(), "an armed fuse should lock its setting");
            bomb.disarm(null);
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void redstoneOnAnyCellLightsTheFuse(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        NuclearBombTier tier = NuclearBombTier.MEDIUM;
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), facing));
        entity(helper, MASTER).fit(BombFuse.TIMED);
        helper.assertTrue(!entity(helper, MASTER).armed(), "a fresh bomb should be safe");
        helper.setBlock(MASTER.offset(-3, -1, -1), Blocks.REDSTONE_BLOCK);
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
        Vec3 centre = Vec3.atCenterOf(helper.absolutePos(MASTER));
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), Direction.SOUTH));
        entity(helper, MASTER).fit(BombFuse.TIMED);
        entity(helper, MASTER).setTimerSeconds(3);
        helper.setBlock(MASTER.above(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            helper.assertTrue(burstNear(centre, 1.0D).isPresent(), "still burning");
            float power = burstNear(centre, 1.0D).orElseThrow().power();
            NukeEffects.clearAll(helper.getLevel().getServer());
            helper.assertBlockNotPresent(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), MASTER);
            helper.assertTrue(power == tier.power(), "yield was " + power);
        });
    }

    @GameTest(template = TEMPLATE)
    public static void aTickingFuseKeepsItsChunkLoaded(GameTestHelper helper) {
        BlockPos master = helper.absolutePos(MASTER);
        helper.setBlock(MASTER, bomb(SplittheAtom.NUCLEAR_BOMB_SMALL.get(), Direction.SOUTH));
        NuclearBombBlockEntity bomb = entity(helper, MASTER);
        bomb.fit(BombFuse.TIMED);
        bomb.setTimerSeconds(60);
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(!chunkHeld(helper.getLevel(), master), "a safe bomb should not hold its chunk");
            bomb.redstone(true);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(chunkHeld(helper.getLevel(), master), "a counting fuse should hold its chunk");
                bomb.disarm(null);
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(!chunkHeld(helper.getLevel(), master), "a defused bomb should let its chunk go");
                    bomb.redstone(false);
                    bomb.redstone(true);
                    helper.runAfterDelay(2, () -> {
                        helper.assertTrue(chunkHeld(helper.getLevel(), master), "a relit fuse should hold again");
                        helper.setBlock(MASTER, Blocks.AIR);
                        helper.runAfterDelay(2, () -> {
                            helper.assertTrue(!chunkHeld(helper.getLevel(), master),
                                    "a broken bomb should let its chunk go");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    private static boolean chunkHeld(ServerLevel level, BlockPos owner) {
        net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
        net.minecraft.world.level.ForcedChunksSavedData data = level.getDataStorage()
                .computeIfAbsent(net.minecraft.world.level.ForcedChunksSavedData.factory(), "chunks");
        net.neoforged.neoforge.common.world.chunk.ForcedChunkManager.writeModForcedChunks(saved,
                data.getBlockForcedChunks(), data.getEntityForcedChunks());
        net.minecraft.nbt.CompoundTag pos = net.neoforged.neoforge.common.world.chunk.ForcedChunkManager.writeBlockPos(owner);
        for (net.minecraft.nbt.Tag controller : saved.getList("ModForced", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            net.minecraft.nbt.CompoundTag entry = (net.minecraft.nbt.CompoundTag) controller;
            if (!entry.getString("Controller").equals(SplittheAtom.MODID + ":bomb_fuse")) {
                continue;
            }
            for (net.minecraft.nbt.Tag chunk : entry.getList("ModForced", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                net.minecraft.nbt.CompoundTag forced = (net.minecraft.nbt.CompoundTag) chunk;
                if (forced.getLong("Chunk") == new net.minecraft.world.level.ChunkPos(owner).toLong()
                        && forced.getList("TickingBlocks", net.minecraft.nbt.Tag.TAG_COMPOUND).contains(pos)) {
                    return true;
                }
            }
        }
        return false;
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
