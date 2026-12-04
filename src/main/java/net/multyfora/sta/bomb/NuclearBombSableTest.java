package net.multyfora.sta.bomb;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.joml.Vector3d;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.nuke.Emp;
import net.multyfora.sta.nuke.NukeEffects;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class NuclearBombSableTest {

    private static final String TEMPLATE = "empty16x32x16";

    private record Ship(ServerSubLevel subLevel, BlockPos anchor, BlockPos plotAnchor) {

        BlockPos plot(BlockPos world) {
            return plotAnchor.offset(world.subtract(anchor));
        }

        Vec3 position() {
            return JOMLConversion.toMojang(subLevel.logicalPose().position());
        }
    }

    private static Ship assemble(GameTestHelper helper, List<BlockPos> relative) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> blocks = new ArrayList<>();
        BlockPos min = null;
        BlockPos max = null;
        for (BlockPos rel : relative) {
            BlockPos abs = helper.absolutePos(rel);
            blocks.add(abs);
            min = min == null ? abs : BlockPos.min(min, abs);
            max = max == null ? abs : BlockPos.max(max, abs);
        }
        BlockPos anchor = blocks.get(0);
        ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks(level, anchor, blocks, new BoundingBox3i(min, max));
        return new Ship(subLevel, anchor, subLevel.getPlot().getCenterBlock());
    }

    private static NuclearBombBlockEntity bombAt(GameTestHelper helper, BlockPos pos) {
        return (NuclearBombBlockEntity) helper.getLevel().getBlockEntity(pos);
    }

    private static java.util.Optional<NukeEffects.Burst> near(Vec3 column) {
        return NukeEffects.recentBursts().stream()
                .filter(b -> Math.hypot(b.pos().x - column.x, b.pos().z - column.z) < 2.0D).findFirst();
    }

    private static boolean skip(GameTestHelper helper) {
        if (!SableCompat.loaded()) {
            helper.succeed();
            return true;
        }
        return false;
    }

    private static Ship smallBomb(GameTestHelper helper, BlockPos rel, BombFuse fuse) {
        helper.setBlock(rel, SplittheAtom.NUCLEAR_BOMB_SMALL.get().defaultBlockState()
                .setValue(NuclearBombBlock.FACING, Direction.NORTH));
        ((NuclearBombBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(rel))).fit(fuse);
        return assemble(helper, List.of(rel));
    }

    @GameTest(template = TEMPLATE)
    public static void aMultiblockBombBoardsAShipInOnePiece(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos master = new BlockPos(7, 18, 7);
        NuclearBombTier tier = NuclearBombTier.MEDIUM;
        helper.setBlock(master, SplittheAtom.NUCLEAR_BOMB_MEDIUM.get().defaultBlockState()
                .setValue(NuclearBombBlock.FACING, Direction.NORTH));
        ((NuclearBombBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(master))).fit(BombFuse.TIMED);
        BlockPos absMaster = helper.absolutePos(master);
        List<BlockPos> rel = new ArrayList<>();
        rel.add(master);
        for (int[] c : tier.cells()) {
            rel.add(master.offset(c[0], c[1], c[2]));
        }
        Ship ship = assemble(helper, rel);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(level.getBlockState(absMaster).isAir(), "the bomb should have left the ground");
        BlockPos plotMaster = ship.plot(absMaster);
        helper.assertTrue(level.getBlockState(plotMaster).getBlock() instanceof NuclearBombBlock, "the master should be aboard");
        long parts = tier.cells().stream()
                .filter(c -> level.getBlockState(tier.world(plotMaster, c[0], c[1], c[2], Direction.NORTH))
                        .getBlock() instanceof NuclearBombPartBlock)
                .count();
        helper.assertTrue(parts == tier.cells().size(), "only " + parts + " of " + tier.cells().size() + " cells came aboard");
        helper.assertTrue(bombAt(helper, plotMaster).fuseType() == BombFuse.TIMED, "the fuse should travel with the bomb");
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(absMaster).inflate(8.0D));
        helper.assertTrue(drops.isEmpty(), "assembly dropped " + drops);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void theTailDragsADroppedBombNoseDown(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos master = new BlockPos(7, 18, 7);
        NuclearBombTier tier = NuclearBombTier.MEDIUM;
        helper.setBlock(master, SplittheAtom.NUCLEAR_BOMB_MEDIUM.get().defaultBlockState()
                .setValue(NuclearBombBlock.FACING, Direction.NORTH));
        List<BlockPos> rel = new ArrayList<>();
        rel.add(master);
        for (int[] c : tier.cells()) {
            rel.add(master.offset(c[0], c[1], c[2]));
        }
        Ship ship = assemble(helper, rel);
        RigidBodyHandle handle = RigidBodyHandle.of(ship.subLevel());
        Vector3d start = new Vector3d(ship.subLevel().logicalPose().position()).add(0.0D, 160.0D, 0.0D);
        handle.teleport(start, ship.subLevel().logicalPose().orientation());
        helper.runAfterDelay(60, () -> {
            Vec3 nose = ship.subLevel().logicalPose().transformNormal(tier.nose(Direction.NORTH));
            double fell = start.y - ship.position().y;
            helper.assertTrue(fell > 20.0D, "the bomb only fell " + fell + " blocks");
            helper.assertTrue(nose.y < -0.7D, "the nose points " + nose + " after falling " + fell + " blocks");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void aBombOnAShipBurstsWhereTheShipIs(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos rel = new BlockPos(7, 16, 7);
        Ship ship = smallBomb(helper, rel, BombFuse.TIMED);
        BlockPos plot = ship.plot(helper.absolutePos(rel));
        NuclearBombBlockEntity bomb = bombAt(helper, plot);
        helper.assertTrue(bomb != null, "the bomb should be aboard");
        Vec3 shipAt = ship.position();
        helper.assertTrue(Vec3.atCenterOf(plot).distanceTo(shipAt) > 100.0D, "the plot should be far from the ship");
        bomb.detonate();
        var burst = NuclearBombTest.burstNear(shipAt, 2.0D);
        NukeEffects.clearAll(helper.getLevel().getServer());
        helper.assertTrue(burst.isPresent(), "no burst within 2 blocks of the ship at " + shipAt);
        helper.assertTrue(NuclearBombTest.burstNear(Vec3.atCenterOf(plot), 4.0D).isEmpty(), "it burst in the plot");
        helper.assertTrue(helper.getLevel().getBlockState(plot).isAir(), "the bomb should be gone");
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void anAltitudeFuseReadsTheFallingShipsHeight(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos rel = new BlockPos(7, 24, 7);
        Ship ship = smallBomb(helper, rel, BombFuse.ALTITUDE);
        BlockPos plot = ship.plot(helper.absolutePos(rel));
        NuclearBombBlockEntity bomb = bombAt(helper, plot);
        double startY = ship.position().y;
        bomb.setAltitude((int) Math.floor(startY) - 5);
        helper.getLevel().setBlockAndUpdate(plot.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.assertTrue(bomb.armed(), "the pulse should arm the altitude fuse");
        Vec3 column = ship.position();
        helper.runAfterDelay(2, () -> helper.assertTrue(near(column).isEmpty(),
                "it went off above its height, so it read the plot and not the ship"));
        helper.succeedWhen(() -> {
            helper.assertTrue(near(column).isPresent(), "still falling");
            Vec3 burst = near(column).orElseThrow().pos();
            NukeEffects.clearAll(helper.getLevel().getServer());
            helper.assertTrue(burst.y < startY - 4.0D && burst.y > startY - 7.0D,
                    "burst at y " + burst.y + " for a fall from " + startY);
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void anArmedImpactFuseFiresWhenTheShipLands(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos rel = new BlockPos(7, 14, 7);
        Ship ship = smallBomb(helper, rel, BombFuse.IMPACT);
        BlockPos plot = ship.plot(helper.absolutePos(rel));
        Vec3 column = ship.position();
        helper.getLevel().setBlockAndUpdate(plot.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        helper.assertTrue(bombAt(helper, plot).armed(), "the pulse should arm the impact fuse");
        helper.succeedWhen(() -> {
            helper.assertTrue(near(column).isPresent(), "no impact yet");
            Vec3 burst = near(column).orElseThrow().pos();
            NukeEffects.clearAll(helper.getLevel().getServer());
            helper.assertTrue(burst.y < helper.absolutePos(rel).getY() - 8.0D, "it went off at y " + burst.y
                    + " before reaching the ground");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void anUnarmedImpactFuseSurvivesALanding(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos rel = new BlockPos(7, 14, 7);
        Ship ship = smallBomb(helper, rel, BombFuse.IMPACT);
        BlockPos plot = ship.plot(helper.absolutePos(rel));
        Vec3 column = ship.position();
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(near(column).isEmpty(), "an unarmed impact fuse went off");
            helper.assertTrue(ship.position().y < helper.absolutePos(rel).getY() - 8.0D, "the ship never landed");
            helper.assertTrue(helper.getLevel().getBlockState(plot).getBlock() instanceof NuclearBombBlock,
                    "the bomb should still be aboard");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void theEmpReachesRedstoneOnAShip(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos rel = new BlockPos(7, 4, 7);
        helper.setBlock(rel, Blocks.REDSTONE_BLOCK);
        helper.setBlock(rel.below(), Blocks.STONE);
        Ship ship = assemble(helper, List.of(rel, rel.below()));
        BlockPos plot = ship.plot(helper.absolutePos(rel));
        ServerLevel level = helper.getLevel();
        helper.assertTrue(level.getBlockState(plot).is(Blocks.REDSTONE_BLOCK), "the redstone should be aboard");
        boolean[] flickered = {false};
        Emp.Pulse[] pulse = {null};
        helper.runAfterDelay(3, () -> {
            pulse[0] = Emp.pulse(level, ship.position().add(3.0D, 0.0D, 0.0D), 8.0D);
            helper.assertTrue(Emp.strength(level, plot) > 0.0D, "the pulse should reach into the ship's plot");
        });
        helper.onEachTick(() -> flickered[0] |= level.getBlockState(plot).getSignal(level, plot, Direction.UP) == 0);
        helper.runAfterDelay(80, () -> {
            Emp.end(level.getServer(), pulse[0]);
            helper.assertTrue(flickered[0], "redstone on the ship never flickered");
            helper.assertTrue(level.getBlockState(plot).getSignal(level, plot, Direction.UP) == 15,
                    "redstone on the ship should settle once the pulse ends");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void theShockwaveShovesAShip(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos rel = new BlockPos(7, 4, 7);
        helper.setBlock(rel, Blocks.OBSIDIAN);
        Ship ship = assemble(helper, List.of(rel));
        RigidBodyHandle handle = RigidBodyHandle.of(ship.subLevel());
        helper.runAfterDelay(2, () -> {
            Vec3 at = ship.position();
            double before = handle.getLinearVelocity(new Vector3d()).x;
            SableCompat.push(helper.getLevel(), at.add(-6.0D, 0.0D, 0.0D), 20.0F, 8.0D, new HashSet<>());
            helper.runAfterDelay(2, () -> {
                double after = handle.getLinearVelocity(new Vector3d()).x;
                helper.assertTrue(after > before + 1.0D, "the ship moved " + before + " -> " + after + " m/s away from the blast");
                helper.succeed();
            });
        });
    }

    @GameTest(template = TEMPLATE)
    public static void aCloseBlastTearsAShipApart(GameTestHelper helper) {
        if (skip(helper)) {
            return;
        }
        BlockPos rel = new BlockPos(7, 4, 7);
        helper.setBlock(rel, Blocks.STONE);
        helper.setBlock(rel.above(), Blocks.OAK_PLANKS);
        helper.setBlock(rel.above(2), Blocks.OBSIDIAN);
        Ship ship = assemble(helper, List.of(rel, rel.above(), rel.above(2)));
        ServerLevel level = helper.getLevel();
        BlockPos stone = ship.plot(helper.absolutePos(rel));
        helper.runAfterDelay(2, () -> {
            SableCompat.push(level, ship.position().add(-5.0D, 0.0D, 0.0D), 20.0F, 8.0D, new HashSet<>());
            helper.assertTrue(level.getBlockState(stone).isAir(), "stone this close to a 20 kt burst should be gone");
            helper.assertTrue(level.getBlockState(stone.above()).isAir(), "planks this close should be gone");
            helper.assertTrue(level.getBlockState(stone.above(2)).is(Blocks.OBSIDIAN), "obsidian should ride it out");
            helper.succeed();
        });
    }
}
