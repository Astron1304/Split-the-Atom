package net.multyfora.sta.vat;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

public final class SteelVatStructure {

    public static final int MIN_RADIUS = 1;
    public static final int MAX_RADIUS = 5;
    public static final int MIN_HEIGHT = 4;
    public static final int MAX_HEIGHT = 32;
    private static final int MAX_MEMBERS = footprintCount(MAX_RADIUS) + (MAX_HEIGHT - 1) * wallCount(MAX_RADIUS);

    private SteelVatStructure() {
    }

    public enum Port {
        NONE, INPUT, OUTPUT
    }

    public record Shape(BlockPos center, int radius, int height) {

        public int width() {
            return 2 * radius + 3;
        }

        public int interiorBlocks() {
            return interiorCount(radius) * (height - 1);
        }

        public int outputLayer() {
            return (height - 2) / 2;
        }

        public Port portAt(BlockPos pos) {
            int dx = pos.getX() - center.getX();
            int dz = pos.getZ() - center.getZ();
            int layer = pos.getY() - center.getY();
            if (!isFlatMiddle(dx, dz, radius)) {
                return Port.NONE;
            }
            if (layer == outputLayer()) {
                return Port.OUTPUT;
            }
            return layer == outputLayer() + 1 ? Port.INPUT : Port.NONE;
        }
    }

    public static boolean isInterior(int dx, int dz, int radius) {
        return Math.abs(dx) + Math.abs(dz) <= radius;
    }

    public static boolean inFootprint(int dx, int dz, int radius) {
        return Math.abs(dx) + Math.abs(dz) <= radius + 2 && Math.max(Math.abs(dx), Math.abs(dz)) <= radius + 1;
    }

    public static boolean isWall(int dx, int dz, int radius) {
        return inFootprint(dx, dz, radius) && !isInterior(dx, dz, radius);
    }

    static boolean isFlatMiddle(int dx, int dz, int radius) {
        return dx == 0 && Math.abs(dz) == radius + 1 || dz == 0 && Math.abs(dx) == radius + 1;
    }

    static int interiorCount(int radius) {
        return 2 * radius * radius + 2 * radius + 1;
    }

    static int footprintCount(int radius) {
        int count = 0;
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                if (inFootprint(dx, dz, radius)) {
                    count++;
                }
            }
        }
        return count;
    }

    static int wallCount(int radius) {
        return footprintCount(radius) - interiorCount(radius);
    }

    public static boolean isVat(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(SplittheAtom.STEEL_VAT.get());
    }

    static void rebuild(Level level, BlockPos start) {
        if (level.isClientSide || !level.isLoaded(start) || !isVat(level, start)) {
            return;
        }

        Set<BlockPos> members = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        members.add(start.immutable());
        frontier.add(start.immutable());
        boolean overflow = false;
        while (!frontier.isEmpty() && !overflow) {
            BlockPos pos = frontier.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (members.contains(next)) {
                    continue;
                }
                if (!level.isLoaded(next)) {
                    return;
                }
                if (!isVat(level, next)) {
                    continue;
                }
                members.add(next);
                frontier.add(next);
                if (members.size() > MAX_MEMBERS) {
                    overflow = true;
                    break;
                }
            }
        }

        Shape shape = overflow ? null : match(level, members);
        SteelVatBlockEntity controller = shape == null ? null : vatAt(level, shape.center());
        if (controller == null) {
            shape = null;
        }

        for (BlockPos pos : members) {
            SteelVatBlockEntity part = vatAt(level, pos);
            if (part != null) {
                part.assign(shape);
            }
        }
    }

    private static Shape match(Level level, Set<BlockPos> members) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos pos : members) {
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
        }

        int width = maxX - minX + 1;
        int height = maxY - minY + 1;
        int radius = (width - 3) / 2;
        if (maxZ - minZ + 1 != width || width % 2 == 0 || radius < MIN_RADIUS || radius > MAX_RADIUS
                || height < MIN_HEIGHT || height > MAX_HEIGHT) {
            return null;
        }
        if (members.size() != footprintCount(radius) + (height - 1) * wallCount(radius)) {
            return null;
        }

        BlockPos center = new BlockPos(minX + radius + 1, minY, minZ + radius + 1);
        for (BlockPos pos : members) {
            int dx = pos.getX() - center.getX();
            int dz = pos.getZ() - center.getZ();
            boolean fits = pos.getY() == minY ? inFootprint(dx, dz, radius) : isWall(dx, dz, radius);
            if (!fits) {
                return null;
            }
        }

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = minY + 1; y <= maxY; y++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (isInterior(dx, dz, radius)
                            && !level.getBlockState(cursor.set(center.getX() + dx, y, center.getZ() + dz)).isAir()) {
                        return null;
                    }
                }
            }
        }
        return new Shape(center, radius, height);
    }

    static Layer layerAt(Level level, BlockPos pos) {
        int limit = footprintCount(MAX_RADIUS);
        Set<BlockPos> cells = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        cells.add(pos.immutable());
        frontier.add(pos.immutable());
        while (!frontier.isEmpty()) {
            BlockPos cell = frontier.poll();
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos next = cell.relative(direction);
                if (!cells.contains(next) && isVat(level, next)) {
                    if (cells.size() >= limit) {
                        return null;
                    }
                    cells.add(next);
                    frontier.add(next);
                }
            }
        }

        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos cell : cells) {
            minX = Math.min(minX, cell.getX());
            minZ = Math.min(minZ, cell.getZ());
            maxX = Math.max(maxX, cell.getX());
            maxZ = Math.max(maxZ, cell.getZ());
        }
        int width = maxX - minX + 1;
        int radius = (width - 3) / 2;
        if (maxZ - minZ + 1 != width || width % 2 == 0 || radius < MIN_RADIUS || radius > MAX_RADIUS) {
            return null;
        }

        BlockPos center = new BlockPos(minX + radius + 1, pos.getY(), minZ + radius + 1);
        boolean full = cells.size() == footprintCount(radius);
        if (!full && cells.size() != wallCount(radius)) {
            return null;
        }
        for (BlockPos cell : cells) {
            int dx = cell.getX() - center.getX();
            int dz = cell.getZ() - center.getZ();
            if (full ? !inFootprint(dx, dz, radius) : !isWall(dx, dz, radius)) {
                return null;
            }
        }
        return new Layer(center, radius, full);
    }

    record Layer(BlockPos center, int radius, boolean full) {
    }

    static SteelVatBlockEntity vatAt(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SteelVatBlockEntity vat ? vat : null;
    }
}
