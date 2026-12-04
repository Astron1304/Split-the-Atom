package net.multyfora.sta.tank;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.Deque;
import java.util.List;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.reactor.ReactorHeatPipeBlock;
import net.multyfora.sta.tank.SteamGeneratorBundle.Layout;
import net.multyfora.sta.tank.SteamGeneratorBundle.Port;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.gametest.GameTestHolder;

@GameTestHolder(SplittheAtom.MODID)
public class SteamGeneratorBundleTest {

    private record Case(int width, int height, List<Port> ports) {

        @Override
        public String toString() {
            return width + "x" + height + "x" + width + " " + ports;
        }
    }

    private static Port port(Direction face, int x, int y, int z) {
        return new Port(face, x, y, z);
    }

    private static final List<Case> CASES = List.of(
            new Case(1, 1, List.of(port(Direction.WEST, 0, 0, 0))),
            new Case(1, 2, List.of(port(Direction.WEST, 0, 0, 0), port(Direction.EAST, 0, 0, 0))),
            new Case(1, 3, List.of(port(Direction.NORTH, 0, 1, 0))),
            new Case(1, 2, List.of(port(Direction.DOWN, 0, 0, 0))),
            new Case(1, 2, List.of(port(Direction.UP, 0, 1, 0))),
            new Case(2, 1, List.of(port(Direction.NORTH, 0, 0, 0), port(Direction.SOUTH, 1, 0, 1))),
            new Case(2, 2, List.of(port(Direction.WEST, 0, 0, 0))),
            new Case(2, 3, List.of(port(Direction.WEST, 0, 0, 1), port(Direction.EAST, 1, 0, 0))),
            new Case(2, 2, List.of(port(Direction.DOWN, 0, 0, 0), port(Direction.DOWN, 1, 0, 1))),
            new Case(3, 1, List.of(port(Direction.WEST, 0, 0, 1))),
            new Case(3, 2, List.of(port(Direction.WEST, 0, 0, 0), port(Direction.EAST, 2, 0, 2))),
            new Case(3, 3, List.of(port(Direction.NORTH, 1, 0, 0), port(Direction.SOUTH, 1, 0, 2))),
            new Case(3, 4, List.of(port(Direction.UP, 1, 3, 1))),
            new Case(3, 4, List.of(port(Direction.DOWN, 1, 0, 1))),
            new Case(3, 5, List.of(port(Direction.WEST, 0, 4, 1))),
            new Case(3, 5, List.of(port(Direction.WEST, 0, 1, 1))),
            new Case(4, 4, List.of(port(Direction.WEST, 0, 0, 1), port(Direction.EAST, 3, 0, 2))),
            new Case(4, 6, List.of(port(Direction.NORTH, 0, 2, 0))),
            new Case(5, 5, List.of(port(Direction.WEST, 0, 0, 2))),
            new Case(5, 8, List.of(port(Direction.WEST, 0, 0, 2), port(Direction.EAST, 4, 0, 2))),
            new Case(5, 6, List.of(port(Direction.WEST, 0, 5, 4), port(Direction.NORTH, 4, 2, 0))),
            new Case(5, 2, List.of(port(Direction.NORTH, 0, 0, 0))),
            new Case(5, 4, List.of(port(Direction.WEST, 0, 0, 0))),
            new Case(4, 3, List.of(port(Direction.WEST, 0, 1, 2), port(Direction.NORTH, 2, 1, 0))),
            new Case(5, 2, List.of(port(Direction.SOUTH, 1, 0, 4), port(Direction.NORTH, 2, 0, 0))),
            new Case(1, 129, List.of(port(Direction.WEST, 0, 0, 0))));

    @GameTest(template = "empty3x3x4", timeoutTicks = 200)
    public static void aHeatPipeHoldsBackFlowingWater(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(1, 0, 1);
        helper.setBlock(pipe, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(pipe.west(), Blocks.WATER);
        helper.runAfterDelay(60L, () -> {
            helper.assertBlockPresent(SplittheAtom.REACTOR_HEAT_PIPE.get(), pipe);
            helper.setBlock(pipe.above(), Blocks.WATER);
            helper.setBlock(pipe.above(), SplittheAtom.REACTOR_HEAT_PIPE.get().connected(helper.getLevel(),
                    helper.absolutePos(pipe.above())));
            helper.assertTrue(helper.getBlockState(pipe.above()).getValue(ReactorHeatPipeBlock.WATERLOGGED),
                    "a heat pipe set into water is waterlogged");
            helper.succeed();
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void everyColumnHoldsAHairpinOnOneUnbrokenTube(GameTestHelper helper) {
        for (Case c : CASES) {
            Layout layout = SteamGeneratorBundle.plan(c.width(), c.height(), c.ports());
            helper.assertTrue(layout.routedPorts() == 2,
                    "both ends should reach a heat pipe in " + c + ", only " + layout.routedPorts() + " did");
            helper.assertTrue(pieces(layout) == 1,
                    "the bundle should be one continuous tube in " + c + ", found " + pieces(layout) + " pieces");
            for (int x = 0; x < c.width(); x++) {
                for (int z = 0; z < c.width(); z++) {
                    helper.assertTrue(hasCrown(layout, x, z),
                            "column " + x + "," + z + " should hold a hairpin in " + c);
                }
            }
            for (Port p : c.ports()) {
                helper.assertTrue(reaches(layout, p),
                        "the tube should pass out through the heat pipe at " + p + " in " + c);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void aLoneTankWithNoPipeStillDropsItsEndsIntoTheFloor(GameTestHelper helper) {
        Layout layout = SteamGeneratorBundle.plan(2, 3, List.of());
        helper.assertTrue(pieces(layout) == 1, "the bundle should still be one tube");
        helper.assertTrue(countAt(layout, 0) > 0, "with nowhere to go its ends should run down into the tube sheet");
        helper.succeed();
    }

    @GameTest(template = "empty3x3x4")
    public static void aHeatPipeShowsWhatItJoins(GameTestHelper helper) {
        BlockPos pipe = new BlockPos(1, 0, 1);
        helper.setBlock(pipe, SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(pipe.north(), SplittheAtom.REACTOR_HEAT_PIPE.get());
        helper.setBlock(pipe.east(), SplittheAtom.REINFORCED_TANK.get());
        helper.setBlock(pipe.below(), Blocks.STONE);
        helper.runAfterDelay(2L, () -> {
            BlockState state = helper.getBlockState(pipe);
            helper.assertTrue(side(state, Direction.NORTH) == ReactorHeatPipeBlock.Side.PIPE,
                    "the pipe should run on into the next heat pipe, reading " + state);
            helper.assertTrue(side(state, Direction.EAST) == ReactorHeatPipeBlock.Side.PORT,
                    "and seat a flange on the tank, reading " + state);
            helper.assertTrue(side(state, Direction.DOWN) == ReactorHeatPipeBlock.Side.NONE,
                    "but ignore the stone under it, reading " + state);
            helper.assertTrue(side(helper.getBlockState(pipe.north()), Direction.SOUTH) == ReactorHeatPipeBlock.Side.PIPE,
                    "and the pipe placed first should have turned to meet it");
            helper.setBlock(pipe.east(), Blocks.AIR);
            helper.runAfterDelay(1L, () -> {
                helper.assertTrue(side(helper.getBlockState(pipe), Direction.EAST) == ReactorHeatPipeBlock.Side.NONE,
                        "with the tank gone the flange should go too");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty3x3x4")
    public static void aDeadEndIsSolidWhereItIsDrawn(GameTestHelper helper) {
        BlockState state = SplittheAtom.REACTOR_HEAT_PIPE.get().defaultBlockState()
                .setValue(ReactorHeatPipeBlock.SIDES.get(Direction.NORTH), ReactorHeatPipeBlock.Side.PIPE);
        var bounds = state.getShape(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)).bounds();
        helper.assertTrue(bounds.minZ <= 0.0D && bounds.maxZ >= 11.0D / 16.0D,
                "a pipe joined only to the north runs on to its blind cap past the middle, outline " + bounds);
        helper.assertTrue(bounds.minX <= 3.0D / 16.0D && bounds.maxX >= 13.0D / 16.0D,
                "and the cap is in the outline, " + bounds);
        BlockState bent = state.setValue(ReactorHeatPipeBlock.SIDES.get(Direction.EAST), ReactorHeatPipeBlock.Side.PIPE);
        var fitting = bent.getShape(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)).bounds();
        helper.assertTrue(fitting.minY <= 3.0D / 16.0D && fitting.maxY >= 13.0D / 16.0D,
                "a bend's outline takes in its cast elbow, " + fitting);
        BlockState turned = state.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
        helper.assertTrue(side(turned, Direction.EAST) == ReactorHeatPipeBlock.Side.PIPE
                        && side(turned, Direction.NORTH) == ReactorHeatPipeBlock.Side.NONE,
                "turning the block turns its arms, reading " + turned);
        helper.succeed();
    }

    private static ReactorHeatPipeBlock.Side side(BlockState state, Direction direction) {
        return state.getBlock() instanceof ReactorHeatPipeBlock
                ? state.getValue(ReactorHeatPipeBlock.SIDES.get(direction))
                : null;
    }

    private static int countAt(Layout layout, int y) {
        int n = 0;
        for (int x = 0; x < layout.sizeX(); x++) {
            for (int z = 0; z < layout.sizeX(); z++) {
                if (layout.filled(x, y, z)) {
                    n++;
                }
            }
        }
        return n;
    }

    private static boolean hasCrown(Layout layout, int column, int row) {
        int top = layout.sizeY() - 4;
        for (int y = top - 12; y < top; y++) {
            for (int x = column * 16; x < column * 16 + 16; x++) {
                for (int z = row * 16; z < row * 16 + 16; z++) {
                    if (layout.filled(x, y, z)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean reaches(Layout layout, Port p) {
        int s = layout.sizeX();
        for (int a = 0; a < 16; a++) {
            for (int b = 0; b < 16; b++) {
                int x;
                int y;
                int z;
                switch (p.face()) {
                    case WEST -> { x = 0; y = p.y() * 16 + a; z = p.z() * 16 + b; }
                    case EAST -> { x = s - 1; y = p.y() * 16 + a; z = p.z() * 16 + b; }
                    case NORTH -> { x = p.x() * 16 + b; y = p.y() * 16 + a; z = 0; }
                    case SOUTH -> { x = p.x() * 16 + b; y = p.y() * 16 + a; z = s - 1; }
                    case DOWN -> { x = p.x() * 16 + a; y = 0; z = p.z() * 16 + b; }
                    default -> { x = p.x() * 16 + a; y = layout.sizeY() - 1; z = p.z() * 16 + b; }
                }
                if (layout.filled(x, y, z)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int pieces(Layout layout) {
        BitSet seen = new BitSet();
        int sx = layout.sizeX();
        int sy = layout.sizeY();
        int count = 0;
        BitSet voxels = layout.voxels();
        for (int start = voxels.nextSetBit(0); start >= 0; start = voxels.nextSetBit(start + 1)) {
            if (seen.get(start)) {
                continue;
            }
            count++;
            Deque<Integer> open = new ArrayDeque<>();
            open.add(start);
            seen.set(start);
            while (!open.isEmpty()) {
                int i = open.poll();
                int x = i % sx;
                int z = (i / sx) % sx;
                int y = i / (sx * sx);
                for (Direction d : Direction.values()) {
                    int nx = x + d.getStepX();
                    int ny = y + d.getStepY();
                    int nz = z + d.getStepZ();
                    if (nx < 0 || ny < 0 || nz < 0 || nx >= sx || ny >= sy || nz >= sx) {
                        continue;
                    }
                    int j = (ny * sx + nz) * sx + nx;
                    if (voxels.get(j) && !seen.get(j)) {
                        seen.set(j);
                        open.add(j);
                    }
                }
            }
        }
        return count;
    }
}
