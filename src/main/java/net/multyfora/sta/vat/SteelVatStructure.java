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

    public static final int MIN_WIDTH = 5;
    public static final int MAX_WIDTH = 10;
    public static final int MAX_HEIGHT = 32;
    private static final int MAX_MEMBERS = MAX_WIDTH * MAX_WIDTH + (MAX_HEIGHT - 1) * (4 * MAX_WIDTH - 4);

    private SteelVatStructure() {
    }

    public record Shape(BlockPos origin, int width, int height) {

        public int interiorBlocks() {
            return (width - 2) * (width - 2) * (height - 1);
        }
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
        SteelVatBlockEntity controller = shape == null ? null : vatAt(level, shape.origin());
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
        if (maxZ - minZ + 1 != width || width < MIN_WIDTH || width > MAX_WIDTH
                || height < 2 || height > MAX_HEIGHT) {
            return null;
        }
        if (members.size() != width * width + (height - 1) * (4 * width - 4)) {
            return null;
        }
        for (BlockPos pos : members) {
            if (pos.getY() != minY && !onRim(pos.getX(), pos.getZ(), minX, maxX, minZ, maxZ)) {
                return null;
            }
        }

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = minY + 1; y <= maxY; y++) {
            for (int x = minX + 1; x < maxX; x++) {
                for (int z = minZ + 1; z < maxZ; z++) {
                    if (!level.getBlockState(cursor.set(x, y, z)).isAir()) {
                        return null;
                    }
                }
            }
        }
        return new Shape(new BlockPos(minX, minY, minZ), width, height);
    }

    private static boolean onRim(int x, int z, int minX, int maxX, int minZ, int maxZ) {
        return x == minX || x == maxX || z == minZ || z == maxZ;
    }

    static SteelVatBlockEntity vatAt(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SteelVatBlockEntity vat ? vat : null;
    }
}
