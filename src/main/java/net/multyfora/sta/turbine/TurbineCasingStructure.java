package net.multyfora.sta.turbine;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.SplittheAtom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class TurbineCasingStructure {

    private TurbineCasingStructure() {
    }

    static void sync(Level level, BlockPos master, Direction.Axis axis, TurbineCasing from, TurbineCasing to) {
        int toRadius = to == TurbineCasing.NONE ? -1 : radius(to);
        if (from != TurbineCasing.NONE) {
            int fromRadius = radius(from);
            for (int first = -fromRadius; first <= fromRadius; first++) {
                for (int second = -fromRadius; second <= fromRadius; second++) {
                    if (Math.abs(first) <= toRadius && Math.abs(second) <= toRadius) {
                        continue;
                    }
                    removeOwned(level, master, cellAt(master, axis, first, second));
                }
            }
        }
        if (to != TurbineCasing.NONE) {
            for (int first = -toRadius; first <= toRadius; first++) {
                for (int second = -toRadius; second <= toRadius; second++) {
                    occupy(level, master, cellAt(master, axis, first, second));
                }
            }
        }
    }

    static void clear(Level level, BlockPos master, Direction.Axis axis, TurbineCasing casing) {
        int radius = radius(casing);
        for (int first = -radius; first <= radius; first++) {
            for (int second = -radius; second <= radius; second++) {
                removeOwned(level, master, cellAt(master, axis, first, second));
            }
        }
    }

    static List<BlockPos> footprint(BlockPos master, Direction.Axis axis, TurbineCasing casing) {
        List<BlockPos> cells = new ArrayList<>();
        if (casing == TurbineCasing.NONE) {
            return cells;
        }
        int radius = radius(casing);
        for (int first = -radius; first <= radius; first++) {
            for (int second = -radius; second <= radius; second++) {
                BlockPos cell = cellAt(master, axis, first, second);
                if (!cell.equals(master)) {
                    cells.add(cell);
                }
            }
        }
        return cells;
    }

    static boolean canOccupy(Level level, BlockPos master, Direction.Axis axis, TurbineCasing casing) {
        for (BlockPos cell : footprint(master, axis, casing)) {
            BlockState existing = level.getBlockState(cell);
            if (level.getBlockEntity(cell) instanceof TurbineCasingStructuralBlockEntity structure) {
                if (!master.equals(structure.getMaster())) {
                    return false;
                }
            } else if (!existing.canBeReplaced()) {
                return false;
            }
        }
        return true;
    }

    private static void occupy(Level level, BlockPos master, BlockPos cell) {
        if (cell.equals(master)) {
            return;
        }
        BlockState existing = level.getBlockState(cell);
        if (existing.getBlock() instanceof TurbineCasingStructuralBlock || !existing.canBeReplaced()) {
            return;
        }
        BlockState placed = SplittheAtom.TURBINE_CASING_STRUCTURE.get().defaultBlockState();
        level.setBlock(cell, placed, Block.UPDATE_ALL);
        if (level.getBlockEntity(cell) instanceof TurbineCasingStructuralBlockEntity structure) {
            structure.setMaster(master);
            level.sendBlockUpdated(cell, placed, placed, Block.UPDATE_CLIENTS);
            refreshConnections(level, cell);
        }
    }

    static void refreshConnections(Level level, BlockPos cell) {
        BlockState state = level.getBlockState(cell);
        level.invalidateCapabilities(cell);
        state.updateNeighbourShapes(level, cell, Block.UPDATE_ALL);
        level.updateNeighborsAt(cell, state.getBlock());
    }

    private static void removeOwned(Level level, BlockPos master, BlockPos cell) {
        if (level.getBlockEntity(cell) instanceof TurbineCasingStructuralBlockEntity structure
                && master.equals(structure.getMaster())) {
            TurbineCasingStructuralBlock.remove(level, cell);
        }
    }

    private static BlockPos cellAt(BlockPos master, Direction.Axis axis, int first, int second) {
        return switch (axis) {
            case X -> master.offset(0, first, second);
            case Y -> master.offset(first, 0, second);
            case Z -> master.offset(first, second, 0);
        };
    }

    static int radius(TurbineCasing casing) {
        return switch (casing) {
            case SMALL -> 2;
            case MEDIUM, BIG -> 3;
            default -> 0;
        };
    }
}
