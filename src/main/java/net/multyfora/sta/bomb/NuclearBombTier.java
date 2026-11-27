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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public enum NuclearBombTier implements StringRepresentable {

    SMALL("small", 20.0F, 200, 0, 0, 0, 0, new double[][] {
            {-8, -8, -6, 4, 4, 6},
            {4, -5, -3, 5, 1, 3},
            {5, -6, -4, 8, 2, 4},
            {-4, 4, -3, 2, 8, 3}
    }, new int[0][]),

    MEDIUM("medium", 200.0F, 300, 2, -1, 1, 1, new double[][] {
            {-40, -24, -24, 8, 8, 8},
            {8, -18, -18, 24, 2, 2},
            {24, -24, -24, 40, 8, 8},
            {-25, 8, -16, -1, 21, 0}
    }, new int[][] {{-1, 0, -1}, {-1, 0, 0}, {1, 0, -1}, {1, 0, 0}}),

    LARGE("large", 2000.0F, 400, 4, -2, 2, 2, new double[][] {
            {-72, -40, -24, 24, 8, 24},
            {24, -32, -16, 40, 0, 16},
            {40, -31, -15, 60, -1, 15},
            {60, -39, -23, 72, 7, 23},
            {-10, 8, -7, 20, 21, 7},
            {-48, 8, -9, -21, 31, 9}
    }, new int[][] {
            {-3, -1, -1}, {-3, -1, 1}, {-3, 1, -1}, {-3, 1, 1},
            {0, -1, -1}, {0, -1, 1}, {0, 1, -1}, {0, 1, 1},
            {3, -1, -1}, {3, -1, 1}, {3, 1, -1}
    }),

    SMALL_STAND("small_stand", 0.0F, 0, 0, 0, 0, 0, new double[][] {
            {-7, -8, -7, 7, -4, -3},
            {-7, -8, 3, 7, -4, 7},
            {-6, -4, -6, -3, 5, -3},
            {-6, -4, 3, -3, 5, 6},
            {0, -4, -6, 3, 5, -3},
            {0, -4, 3, 3, 5, 6},
            {-6, 5, -7, -3, 8, 7},
            {0, 5, -7, 3, 8, 7}
    }, new int[0][]),

    MEDIUM_STAND("medium_stand", 0.0F, 0, 2, 0, 0, 2, new double[][] {
            {-40, -8, -27, 24, 0, -21},
            {-40, -8, 5, 24, 0, 11},
            {-34, 0, -29, -26, 8, 13},
            {-6, 0, -29, 2, 8, 13},
            {-20, -6, -21, -12, -2, 5}
    }, new int[][] {{-1, 0, -1}, {-1, 0, 0}, {1, 0, -1}, {1, 0, 0}}),

    LARGE_STAND("large_stand", 0.0F, 0, 3, 0, 0, 2, new double[][] {
            {-56, -8, -28, 40, 0, -18},
            {-56, -8, 18, 40, 0, 28},
            {-54, 0, -35, -45, 8, 35},
            {-20, 0, -35, -11, 8, 35},
            {12, 0, -35, 21, 8, 35},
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

    public static Vec3 turn(double x, double y, double z, Direction facing) {
        return switch (facing) {
            case EAST -> new Vec3(-z, y, x);
            case SOUTH -> new Vec3(-x, y, -z);
            case WEST -> new Vec3(z, y, -x);
            default -> new Vec3(x, y, z);
        };
    }

    public Vec3 nose(Direction facing) {
        return turn(-1.0D, 0.0D, 0.0D, facing);
    }

    public Vec3 tail(Direction facing) {
        double[] fins = boxes[0];
        for (double[] box : boxes) {
            if (box[3] > fins[3]) {
                fins = box;
            }
        }
        return turn((fins[0] + fins[3]) / 32.0D, (fins[1] + fins[4]) / 32.0D, (fins[2] + fins[5]) / 32.0D, facing);
    }

    public Vec3 body(Direction facing) {
        double[] hull = boxes[0];
        return turn((hull[0] + hull[3]) / 32.0D, (hull[1] + hull[4]) / 32.0D, (hull[2] + hull[5]) / 32.0D, facing);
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
