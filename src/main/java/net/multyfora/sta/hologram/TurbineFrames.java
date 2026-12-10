package net.multyfora.sta.hologram;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.ruminate.Frame;
import net.multyfora.sta.turbine.TurbineLayout;
import net.multyfora.sta.turbine.TurbinePart;
import net.multyfora.sta.turbine.TurbineShapes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

final class TurbineFrames {

    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    private TurbineFrames() {
    }

    static Frame disc(BlockPos pos, TurbinePart part, Direction flow) {
        boolean wide = part.bladeRadius() > TurbinePart.HP_ROTOR.bladeRadius();
        Vec3 along = Vec3.atLowerCornerOf(flow.getNormal());
        Vec3 across = Vec3.atLowerCornerOf(flow.getClockWise().getNormal());
        Vec3 front = Vec3.atCenterOf(pos).subtract(along.scale(0.5D));
        return Frame.builder().prism(octagon(front, across, wide), along).build();
    }

    static Frame casing(TurbineLayout layout) {
        Direction flow = layout.flow();
        Vec3 along = Vec3.atLowerCornerOf(flow.getNormal());
        Vec3 across = Vec3.atLowerCornerOf(flow.getClockWise().getNormal());
        Vec3 base = Vec3.atCenterOf(layout.chest()).subtract(along.scale(0.5D));
        int length = layout.length();
        boolean[] wide = new boolean[length];
        for (int i = 0; i < length; i++) {
            wide[i] = layout.radius(i) > TurbinePart.HP_ROTOR.bladeRadius();
        }
        Frame.Builder frame = Frame.builder();
        List<List<Vec3>> sweep = new ArrayList<>();
        int runStart = 0;
        for (int i = 0; i <= length; i++) {
            Vec3 plane = base.add(along.scale(i));
            if (i < length) {
                sweep.add(octagon(plane, across, wide[i]));
            }
            if (i == 0) {
                frame.loop(octagon(plane, across, wide[0]));
                continue;
            }
            boolean ends = i == length || wide[i] != wide[i - 1];
            if (!ends) {
                continue;
            }
            List<Vec3> closing = octagon(plane, across, wide[i - 1]);
            frame.loop(closing);
            Vec3 back = along.scale(runStart - i);
            for (Vec3 corner : closing) {
                frame.line(corner.add(back), corner);
            }
            if (i < length) {
                frame.loop(octagon(plane, across, wide[i]));
            }
            runStart = i;
        }
        return frame.sweep(sweep, along).build();
    }

    private static List<Vec3> octagon(Vec3 centre, Vec3 across, boolean wide) {
        double flat = wide ? TurbineShapes.LP_FLAT : TurbineShapes.HP_FLAT;
        double cut = (wide ? TurbineShapes.LP_OUTLINE : TurbineShapes.HP_OUTLINE) - flat;
        return Frame.polygon(centre, across, UP, flat, cut, cut, flat, -cut, flat, -flat, cut, -flat, -cut, -cut,
                -flat, cut, -flat, flat, -cut);
    }
}
