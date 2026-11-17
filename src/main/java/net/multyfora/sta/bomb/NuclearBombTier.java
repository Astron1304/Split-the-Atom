package net.multyfora.sta.bomb;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public enum NuclearBombTier implements StringRepresentable {

    SMALL("small", 20.0F, 200, 0, 0, 0, 0, new double[][] {
            {-8, -8, -6, 3, 4, 6},
            {3, -5, -3, 5, 1, 3},
            {5, -6, -4, 8, 2, 4},
            {-3, 3, -2, 1, 8, 2}
    }, new int[0][]),

    MEDIUM("medium", 200.0F, 300, 2, -1, 1, 1, new double[][] {
            {-38, -24, -18, 15, 12, 18},
            {15, -16, -10, 25, 4, 10},
            {25, -22, -16, 40, 10, 16},
            {-22, 11, -8, 2, 24, 8}
    }, new int[][] {{-1, 0, 0}, {1, 0, 0}}),

    LARGE("large", 2000.0F, 400, 4, -2, 2, 2, new double[][] {
            {-70, -33, -25, 27, 17, 25},
            {27, -23, -15, 46, 7, 15},
            {46, -23, -15, 72, 7, 15},
            {60, 16, -12, 72, 22, 12},
            {60, -38, -12, 72, -32, 12},
            {60, -20, 24, 72, 4, 30},
            {60, -20, -30, 72, 4, -24},
            {60, 10, 18, 72, 16, 24},
            {60, 10, -24, 72, 16, -18},
            {60, -32, 18, 72, -26, 24},
            {60, -32, -24, 72, -26, -18},
            {-10, 16, -7, 20, 29, 7},
            {-48, 16, -9, -21, 39, 9},
            {-54, -40, -5, -45, -33, 5},
            {-19, -40, -5, -10, -33, 5},
            {19, -40, -5, 28, -33, 5}
    }, new int[][] {
            {-3, -1, -1}, {-3, -1, 1}, {-3, 1, -1}, {-3, 1, 1},
            {0, -1, -1}, {0, -1, 1}, {0, 1, -1}, {0, 1, 1},
            {3, -1, -1}, {3, -1, 1}, {3, 1, -1}, {3, 1, 1}
    }),

    SMALL_STAND("small_stand", 0.0F, 0, 0, 0, 0, 0, new double[][] {
            {-7, -8, -7, 7, -4, -3},
            {-7, -8, 3, 7, -4, 7},
            {-5, -4, -6, -2, 5, -3},
            {-5, -4, 3, -2, 5, 6},
            {2, -4, -6, 5, 5, -3},
            {2, -4, 3, 5, 5, 6},
            {-5, 5, -7, -2, 8, 7},
            {2, 5, -7, 5, 8, 7}
    }, new int[0][]),

    MEDIUM_STAND("medium_stand", 0.0F, 0, 2, 0, 0, 1, new double[][] {
            {-36, -8, -19, 24, 0, -13},
            {-36, -8, 13, 24, 0, 19},
            {-31, 0, -22, -23, 8, 22},
            {8, 0, -22, 16, 8, 22},
            {-10, -6, -13, -2, -2, 13}
    }, new int[][] {{-1, 0, 0}, {1, 0, 0}}),

    LARGE_STAND("large_stand", 0.0F, 0, 3, 0, 0, 2, new double[][] {
            {-56, -8, -28, 40, 0, -18},
            {-56, -8, 18, 40, 0, 28},
            {-54, 0, -36, -45, 8, 36},
            {-19, 0, -36, -10, 8, 36},
            {19, 0, -36, 28, 8, 36},
            {-36, -6, -18, -28, -2, 18},
            {2, -6, -18, 10, -2, 18}
    }, new int[][] {{-2, 0, -1}, {-2, 0, 1}, {0, 0, -1}, {0, 0, 1}, {2, 0, -1}, {2, 0, 1}});

    private static final int ROTATIONS = 4;

    public static final float FULL_YIELD_ENRICHMENT = 90.0F;

    private final String name;
    private final float power;
    private final int fuseTicks;
    private final int reachX;
    private final int minY;
    private final int maxY;
    private final int reachZ;
    private final double[][] boxes;
    private final int[][] anchors;

    private final VoxelShape[] wholeShape = new VoxelShape[ROTATIONS];
    private List<int[]> cells;

    NuclearBombTier(String name, float power, int fuseTicks, int reachX, int minY, int maxY, int reachZ,
            double[][] boxes, int[][] anchors) {
        this.name = name;
        this.power = power;
        this.fuseTicks = fuseTicks;
        this.reachX = reachX;
        this.minY = minY;
        this.maxY = maxY;
        this.reachZ = reachZ;
        this.boxes = boxes;
        this.anchors = anchors;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public boolean isStand() {
        return this == SMALL_STAND || this == MEDIUM_STAND || this == LARGE_STAND;
    }

    public NuclearBombTier stand() {
        return switch (this) {
            case SMALL -> SMALL_STAND;
            case MEDIUM -> MEDIUM_STAND;
            case LARGE -> LARGE_STAND;
            default -> this;
        };
    }

    public int liftOnStand() {
        return 1 - minY;
    }

    public float power() {
        return power;
    }

    public float power(@Nullable Float enrichment) {
        return enrichment == null ? power : power * Math.min(1.0F, enrichment / FULL_YIELD_ENRICHMENT);
    }

    public int fuseTicks() {
        return fuseTicks;
    }

    public int width() {
        return 2 * reachZ + 1;
    }

    public int height() {
        return maxY - minY + 1;
    }

    public int length() {
        return 2 * reachX + 1;
    }

    public int cellIndex(int x, int y, int z) {
        return (x + reachX) + length() * ((y - minY) + height() * (z + reachZ));
    }

    public int[] cellOffset(int index) {
        int x = index % length() - reachX;
        int rest = index / length();
        return new int[] {x, rest % height() + minY, rest / height() - reachZ};
    }

    public BlockPos world(BlockPos master, int x, int y, int z, Direction facing) {
        return switch (facing) {
            case EAST -> master.offset(-z, y, x);
            case SOUTH -> master.offset(-x, y, -z);
            case WEST -> master.offset(z, y, -x);
            default -> master.offset(x, y, z);
        };
    }

    public BlockPos masterOf(BlockPos cell, int index, Direction facing) {
        int[] o = cellOffset(index);
        return world(cell, -o[0], -o[1], -o[2], facing);
    }

    public BlockPos masterForPlacement(BlockPos clicked, Direction forward) {
        return clicked.relative(forward, reachZ).above(-minY);
    }

    public List<int[]> cells() {
        if (cells == null) {
            List<int[]> found = new ArrayList<>();
            VoxelShape shape = wholeShape(Direction.NORTH);
            for (int z = -reachZ; z <= reachZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int x = -reachX; x <= reachX; x++) {
                        if ((x != 0 || y != 0 || z != 0) && (isAnchor(x, y, z) || occupied(shape, x, y, z))) {
                            found.add(new int[] {x, y, z});
                        }
                    }
                }
            }
            cells = Collections.unmodifiableList(found);
        }
        return cells;
    }

    private boolean isAnchor(int x, int y, int z) {
        for (int[] anchor : anchors) {
            if (anchor[0] == x && anchor[1] == y && anchor[2] == z) {
                return true;
            }
        }
        return false;
    }

    private static boolean occupied(VoxelShape shape, int x, int y, int z) {
        return !clip(shape, x, y, z).isEmpty();
    }

    private static VoxelShape clip(VoxelShape shape, int x, int y, int z) {
        return Shapes.join(shape, Shapes.create(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D), BooleanOp.AND);
    }

    public VoxelShape wholeShape(Direction facing) {
        int turn = facing.get2DDataValue();
        if (wholeShape[turn] == null) {
            VoxelShape shape = Shapes.empty();
            for (double[] box : boxes) {
                double[] c = turned(box, facing);
                shape = Shapes.join(shape, Block.box(c[0] + 8.0D, c[1] + 8.0D, c[2] + 8.0D,
                        c[3] + 8.0D, c[4] + 8.0D, c[5] + 8.0D), BooleanOp.OR);
            }
            wholeShape[turn] = shape.optimize();
        }
        return wholeShape[turn];
    }

    private static double[] turned(double[] b, Direction facing) {
        return switch (facing) {
            case EAST -> new double[] {-b[5], b[1], b[0], -b[2], b[4], b[3]};
            case SOUTH -> new double[] {-b[3], b[1], -b[5], -b[0], b[4], -b[2]};
            case WEST -> new double[] {b[2], b[1], -b[3], b[5], b[4], -b[0]};
            default -> b;
        };
    }

    public VoxelShape outlineFrom(Direction facing, int index) {
        BlockPos offset = world(BlockPos.ZERO, cellOffset(index)[0], cellOffset(index)[1], cellOffset(index)[2], facing);
        return wholeShape(facing).move(-offset.getX(), -offset.getY(), -offset.getZ());
    }

    public VoxelShape collisionFrom(Direction facing, int index) {
        BlockPos offset = world(BlockPos.ZERO, cellOffset(index)[0], cellOffset(index)[1], cellOffset(index)[2], facing);
        return clip(wholeShape(facing), offset.getX(), offset.getY(), offset.getZ())
                .move(-offset.getX(), -offset.getY(), -offset.getZ()).optimize();
    }

    public AABB bounds(BlockPos master, Direction facing) {
        BlockPos a = world(master, -reachX, minY, -reachZ, facing);
        BlockPos b = world(master, reachX, maxY, reachZ, facing);
        return new AABB(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()).expandTowards(1.0D, 1.0D, 1.0D);
    }

    public void buildCells(Level level, BlockPos master, Direction facing) {
        for (int[] c : cells()) {
            BlockPos cell = world(master, c[0], c[1], c[2], facing);
            if (level.getBlockState(cell).canBeReplaced()) {
                level.setBlock(cell, NuclearBombPartBlock.state(this, facing, cellIndex(c[0], c[1], c[2])),
                        Block.UPDATE_ALL);
            }
        }
    }

    public void clearCells(Level level, BlockPos master, Direction facing) {
        for (int[] c : cells()) {
            BlockPos cell = world(master, c[0], c[1], c[2], facing);
            BlockState state = level.getBlockState(cell);
            if (state.getBlock() instanceof NuclearBombPartBlock && state.getValue(NuclearBombPartBlock.TIER) == this) {
                level.removeBlock(cell, false);
            }
        }
    }

    public boolean fits(Level level, BlockPos master, Direction facing) {
        if (!level.getBlockState(master).canBeReplaced()) {
            return false;
        }
        for (int[] c : cells()) {
            if (!level.getBlockState(world(master, c[0], c[1], c[2], facing)).canBeReplaced()) {
                return false;
            }
        }
        return level.getEntitiesOfClass(LivingEntity.class, bounds(master, facing)).isEmpty();
    }
}
