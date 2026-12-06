package net.multyfora.sta.turbine;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class TurbineShapes {

    private static final double STEP = 1.0D / 8.0D;
    private static final double HP_FLAT = 2.625D;
    private static final double HP_DIAGONAL = 3.9375D;
    private static final double LP_FLAT = 3.625D;
    private static final double LP_DIAGONAL = 5.4375D;

    private record CellKey(boolean wide, Direction.Axis flow, int across, int up) {
    }

    private record PartKey(TurbinePart part, Direction.Axis flow) {
    }

    private static final Map<CellKey, VoxelShape> CELLS = new ConcurrentHashMap<>();
    private static final Map<PartKey, VoxelShape> PARTS = new ConcurrentHashMap<>();

    private TurbineShapes() {
    }

    public static int radiusAt(BlockGetter level, BlockPos pos, Direction flow) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TurbinePartBlock block)) {
            return TurbinePart.HP_ROTOR.bladeRadius();
        }
        TurbinePart part = block.part();
        if (part.blading()) {
            return part.bladeRadius();
        }
        BlockState beside = level.getBlockState(part == TurbinePart.STEAM_CHEST ? pos.relative(flow)
                : pos.relative(flow.getOpposite()));
        return beside.getBlock() instanceof TurbinePartBlock next && next.part().blading()
                ? next.part().bladeRadius() : TurbinePart.HP_ROTOR.bladeRadius();
    }

    public static VoxelShape loosePart(TurbinePart part, Direction.Axis flow) {
        return PARTS.computeIfAbsent(new PartKey(part, flow), TurbineShapes::buildPart);
    }

    private static VoxelShape buildPart(PartKey key) {
        double half = switch (key.part()) {
            case HP_ROTOR -> 3.0D;
            case LP_ROTOR, HP_VANES -> 4.0D;
            case LP_VANES -> 5.0D;
            default -> 8.0D;
        };
        if (key.flow() == Direction.Axis.X) {
            return Shapes.or(Block.box(8.0D - half, 0.0D, 0.0D, 8.0D + half, 16.0D, 16.0D),
                    Block.box(0.0D, 6.0D, 6.0D, 16.0D, 10.0D, 10.0D));
        }
        return Shapes.or(Block.box(0.0D, 0.0D, 8.0D - half, 16.0D, 16.0D, 8.0D + half),
                Block.box(6.0D, 6.0D, 0.0D, 10.0D, 10.0D, 16.0D));
    }

    public static VoxelShape casing(BlockGetter level, BlockPos pos, BlockState state) {
        BlockPos.MutableBlockPos cursor = pos.mutable();
        BlockState at = state;
        for (int step = 0; step < 8; step++) {
            if (!(at.getBlock() instanceof TurbineCasingBlock)) {
                return Shapes.block();
            }
            cursor.move(at.getValue(TurbineCasingBlock.FACING));
            at = level.getBlockState(cursor);
            if (at.getBlock() instanceof TurbinePartBlock) {
                Direction flow = at.getValue(TurbinePartBlock.FACING);
                Direction.Axis axis = flow.getAxis();
                int along = axis == Direction.Axis.X ? pos.getX() - cursor.getX() : pos.getZ() - cursor.getZ();
                if (along != 0) {
                    return Shapes.block();
                }
                int across = axis == Direction.Axis.X ? pos.getZ() - cursor.getZ() : pos.getX() - cursor.getX();
                boolean wide = radiusAt(level, cursor, flow) > TurbinePart.HP_ROTOR.bladeRadius();
                return CELLS.computeIfAbsent(new CellKey(wide, axis, across, pos.getY() - cursor.getY()),
                        TurbineShapes::buildCell);
            }
        }
        return Shapes.block();
    }

    private static VoxelShape buildCell(CellKey key) {
        int radius = key.wide() ? TurbinePart.LP_ROTOR.bladeRadius() : TurbinePart.HP_ROTOR.bladeRadius();
        double flat = key.wide() ? LP_FLAT : HP_FLAT;
        double diagonal = key.wide() ? LP_DIAGONAL : HP_DIAGONAL;
        int a = key.across();
        int u = key.up();
        double acrossLo = a - 0.5D - (occupied(radius, a - 1, u) ? 0.0D : 1.0D);
        double acrossHi = a + 0.5D + (occupied(radius, a + 1, u) ? 0.0D : 1.0D);
        double upLo = u - 0.5D - (occupied(radius, a, u - 1) ? 0.0D : 1.0D);
        double upHi = u + 0.5D + (occupied(radius, a, u + 1) ? 0.0D : 1.0D);

        VoxelShape shape = Shapes.empty();
        for (double s = acrossLo; s < acrossHi - 1.0E-6D; s += STEP) {
            double cs = Math.abs(s + STEP / 2.0D);
            if (cs > flat) {
                continue;
            }
            double reach = Math.min(flat, diagonal - cs);
            double limit = snap(reach);
            double from = Math.max(upLo, -limit);
            double to = Math.min(upHi, limit);
            if (to - from < 1.0E-6D) {
                continue;
            }
            double h0 = s - a + 0.5D;
            double h1 = h0 + STEP;
            double v0 = from - u + 0.5D;
            double v1 = to - u + 0.5D;
            VoxelShape column = key.flow() == Direction.Axis.X
                    ? Shapes.box(0.0D, v0, h0, 1.0D, v1, h1)
                    : Shapes.box(h0, v0, 0.0D, h1, v1, 1.0D);
            shape = Shapes.or(shape, column);
        }
        return shape.isEmpty() ? Shapes.block() : shape.optimize();
    }

    private static double snap(double value) {
        return Math.floor(value / STEP + 0.5D) * STEP;
    }

    private static boolean occupied(int radius, int across, int up) {
        return across == 0 && up == 0 || TurbinePart.inCasing(radius, across, up);
    }
}
