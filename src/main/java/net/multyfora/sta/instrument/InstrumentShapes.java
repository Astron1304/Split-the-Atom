package net.multyfora.sta.instrument;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class InstrumentShapes {

    private InstrumentShapes() {
    }

    static Map<Direction, VoxelShape> horizontal(double[]... boxes) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) {
                shape = Shapes.or(shape, turnY(b, facing));
            }
            shapes.put(facing, shape.optimize());
        }
        return shapes;
    }

    static Map<Direction, VoxelShape> all(double[]... boxes) {
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.values()) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) {
                shape = Shapes.or(shape, fromUp(b, facing));
            }
            shapes.put(facing, shape.optimize());
        }
        return shapes;
    }

    private static VoxelShape turnY(double[] b, Direction facing) {
        double x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
        return switch (facing) {
            case SOUTH -> box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case WEST -> box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> box(x0, y0, z0, x1, y1, z1);
        };
    }

    private static VoxelShape fromUp(double[] b, Direction facing) {
        double x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
        return switch (facing) {
            case DOWN -> box(x0, 16 - y1, 16 - z1, x1, 16 - y0, 16 - z0);
            case NORTH -> box(x0, z0, 16 - y1, x1, z1, 16 - y0);
            case SOUTH -> box(16 - x1, z0, y0, 16 - x0, z1, y1);
            case EAST -> box(y0, z0, x0, y1, z1, x1);
            case WEST -> box(16 - y1, z0, 16 - x1, 16 - y0, z1, 16 - x0);
            default -> box(x0, y0, z0, x1, y1, z1);
        };
    }

    private static VoxelShape box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return Shapes.create(new AABB(x0 / 16.0D, y0 / 16.0D, z0 / 16.0D, x1 / 16.0D, y1 / 16.0D, z1 / 16.0D));
    }
}
