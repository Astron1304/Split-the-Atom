package net.multyfora.sta.hologram;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.turbine.TurbineLayout;
import net.multyfora.sta.turbine.TurbinePart;
import net.multyfora.sta.turbine.TurbineShapes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public record HologramFrame(List<Vec3> segments, @Nullable AABB fill, List<List<Vec3>> sweep, Vec3 sweepStep) {

    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    public HologramFrame {
        segments = List.copyOf(segments);
        sweep = List.copyOf(sweep);
    }

    public static HologramFrame box(AABB box, boolean filled) {
        List<Vec3> segments = new ArrayList<>();
        double[] xs = { box.minX, box.maxX };
        double[] ys = { box.minY, box.maxY };
        double[] zs = { box.minZ, box.maxZ };
        for (double y : ys) {
            for (double z : zs) {
                segments.add(new Vec3(box.minX, y, z));
                segments.add(new Vec3(box.maxX, y, z));
            }
        }
        for (double x : xs) {
            for (double z : zs) {
                segments.add(new Vec3(x, box.minY, z));
                segments.add(new Vec3(x, box.maxY, z));
            }
            for (double y : ys) {
                segments.add(new Vec3(x, y, box.minZ));
                segments.add(new Vec3(x, y, box.maxZ));
            }
        }
        return new HologramFrame(segments, filled ? box : null, List.of(), Vec3.ZERO);
    }

    public static HologramFrame disc(BlockPos pos, TurbinePart part, Direction flow) {
        boolean wide = part.bladeRadius() > TurbinePart.HP_ROTOR.bladeRadius();
        Vec3 along = Vec3.atLowerCornerOf(flow.getNormal());
        Vec3 across = Vec3.atLowerCornerOf(flow.getClockWise().getNormal());
        Vec3 front = Vec3.atCenterOf(pos).subtract(along.scale(0.5D));
        List<Vec3> ring = octagon(front, across, wide);
        List<Vec3> segments = new ArrayList<>();
        loop(segments, ring, Vec3.ZERO);
        loop(segments, ring, along);
        for (Vec3 corner : ring) {
            segments.add(corner);
            segments.add(corner.add(along));
        }
        return new HologramFrame(segments, null, List.of(), Vec3.ZERO);
    }

    public static HologramFrame casing(TurbineLayout layout) {
        Direction flow = layout.flow();
        Vec3 along = Vec3.atLowerCornerOf(flow.getNormal());
        Vec3 across = Vec3.atLowerCornerOf(flow.getClockWise().getNormal());
        Vec3 base = Vec3.atCenterOf(layout.chest()).subtract(along.scale(0.5D));
        int length = layout.length();
        boolean[] wide = new boolean[length];
        for (int i = 0; i < length; i++) {
            wide[i] = layout.radius(i) > TurbinePart.HP_ROTOR.bladeRadius();
        }
        List<Vec3> segments = new ArrayList<>();
        List<List<Vec3>> sweep = new ArrayList<>();
        int runStart = 0;
        for (int i = 0; i <= length; i++) {
            Vec3 plane = base.add(along.scale(i));
            if (i < length) {
                sweep.add(octagon(plane, across, wide[i]));
            }
            boolean ends = i == length || i > 0 && wide[i] != wide[i - 1];
            if (i == 0) {
                loop(segments, octagon(plane, across, wide[0]), Vec3.ZERO);
                continue;
            }
            if (!ends) {
                continue;
            }
            List<Vec3> closing = octagon(plane, across, wide[i - 1]);
            loop(segments, closing, Vec3.ZERO);
            Vec3 back = along.scale(runStart - i);
            for (Vec3 corner : closing) {
                segments.add(corner.add(back));
                segments.add(corner);
            }
            if (i < length) {
                loop(segments, octagon(plane, across, wide[i]), Vec3.ZERO);
            }
            runStart = i;
        }
        return new HologramFrame(segments, null, sweep, along);
    }

    private static List<Vec3> octagon(Vec3 centre, Vec3 across, boolean wide) {
        double flat = wide ? TurbineShapes.LP_FLAT : TurbineShapes.HP_FLAT;
        double cut = (wide ? TurbineShapes.LP_DIAGONAL : TurbineShapes.HP_DIAGONAL) - flat;
        double[][] corners = { { flat, cut }, { cut, flat }, { -cut, flat }, { -flat, cut }, { -flat, -cut },
                { -cut, -flat }, { cut, -flat }, { flat, -cut } };
        List<Vec3> ring = new ArrayList<>(8);
        for (double[] corner : corners) {
            ring.add(centre.add(across.scale(corner[0])).add(UP.scale(corner[1])));
        }
        return ring;
    }

    private static void loop(List<Vec3> segments, List<Vec3> ring, Vec3 offset) {
        for (int i = 0; i < ring.size(); i++) {
            segments.add(ring.get(i).add(offset));
            segments.add(ring.get((i + 1) % ring.size()).add(offset));
        }
    }
}
