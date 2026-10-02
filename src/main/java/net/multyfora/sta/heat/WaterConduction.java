package net.multyfora.sta.heat;

import java.util.List;

import com.simibubi.create.foundation.fluid.FluidHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;

public final class WaterConduction {

    private static final int MAX_CONTACT_CHECKS = 512;

    private static final double MINIMUM_DIFFERENCE = 0.001D;

    private WaterConduction() {
    }

    public static void tick(ServerLevel level) {
        if (HeatTuning.CONDUCTION_RATE <= 0.0D) {
            return;
        }

        WaterBodySavedData data = WaterBodySavedData.get(level);
        List<WaterBody> bodies = List.copyOf(data.getBodies());
        double rate = Math.min(1.0D, HeatTuning.CONDUCTION_RATE);
        boolean changed = false;

        for (int i = 0; i < bodies.size(); i++) {
            WaterBody a = bodies.get(i);
            if (!canConduct(a)) {
                continue;
            }
            for (int j = i + 1; j < bodies.size(); j++) {
                WaterBody b = bodies.get(j);
                if (!canConduct(b) || a.getFluid() != b.getFluid()) {
                    continue;
                }
                if (Math.abs(a.getTemperature() - b.getTemperature()) < MINIMUM_DIFFERENCE) {
                    continue;
                }
                if (!areInContact(level, a, b)) {
                    continue;
                }
                changed |= conduct(a, b, rate);
            }
        }

        if (changed) {
            data.setDirty();
        }
    }

    private static boolean canConduct(WaterBody body) {
        return !body.isUnheatable() && body.getBlockCount() > 0;
    }

    private static boolean conduct(WaterBody a, WaterBody b, double rate) {
        double total = a.getBlockCount() + (double) b.getBlockCount();
        if (total <= 0.0D) {
            return false;
        }

        double equilibrium =
                (a.getTemperature() * a.getBlockCount() + b.getTemperature() * b.getBlockCount()) / total;
        double beforeA = a.getTemperature();
        double beforeB = b.getTemperature();

        a.setTemperature(beforeA + (equilibrium - beforeA) * rate);
        b.setTemperature(beforeB + (equilibrium - beforeB) * rate);

        return a.getTemperature() != beforeA || b.getTemperature() != beforeB;
    }

    private static boolean areInContact(Level level, WaterBody a, WaterBody b) {
        Fluid fluid = FluidHelper.convertToStill(a.getFluid());
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (separation(axis, a, b) != 0) {
                continue;
            }

            Direction.Axis u = otherAxis(axis);
            Direction.Axis v = otherAxis(u);
            if (separation(u, a, b) > 0 || separation(v, a, b) > 0) {
                continue;
            }

            int uLo = Math.max(a.min(u), b.min(u));
            int uHi = Math.min(a.max(u), b.max(u));
            int vLo = Math.max(a.min(v), b.min(v));
            int vHi = Math.min(a.max(v), b.max(v));
            if (uLo > uHi || vLo > vHi) {
                continue;
            }

            int from = Math.min(a.max(axis), b.max(axis));
            int to = Math.max(a.min(axis), b.min(axis));
            if (touchingFace(level, fluid, axis, from, to, u, uLo, uHi, v, vLo, vHi)) {
                return true;
            }
        }
        return false;
    }

    private static int separation(Direction.Axis axis, WaterBody a, WaterBody b) {
        return Math.max(b.min(axis) - a.max(axis) - 1, a.min(axis) - b.max(axis) - 1);
    }

    private static Direction.Axis otherAxis(Direction.Axis axis) {
        return switch (axis) {
            case X -> Direction.Axis.Y;
            case Y -> Direction.Axis.Z;
            case Z -> Direction.Axis.X;
        };
    }

    private static boolean touchingFace(Level level, Fluid fluid, Direction.Axis axis, int from, int to,
            Direction.Axis u, int uLo, int uHi, Direction.Axis v, int vLo, int vHi) {
        long points = (long) (uHi - uLo + 1) * (vHi - vLo + 1);
        int step = (int) Math.max(1L, (long) Math.ceil(Math.sqrt(points / (double) MAX_CONTACT_CHECKS)));
        int checks = 0;

        for (int uPos = uLo; uPos <= uHi; uPos += step) {
            for (int vPos = vLo; vPos <= vHi; vPos += step) {
                if (++checks > MAX_CONTACT_CHECKS) {
                    return false;
                }
                boolean joined = true;
                for (int w = from; w <= to && joined; w++) {
                    joined = isFluid(level, fluid, axis, w, u, uPos, v, vPos);
                }
                if (joined) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isFluid(Level level, Fluid fluid, Direction.Axis axis, int w, Direction.Axis u,
            int uPos, Direction.Axis v, int vPos) {
        int x = 0;
        int y = 0;
        int z = 0;
        switch (axis) {
            case X -> x = w;
            case Y -> y = w;
            default -> z = w;
        }
        switch (u) {
            case X -> x = uPos;
            case Y -> y = uPos;
            default -> z = uPos;
        }
        switch (v) {
            case X -> x = vPos;
            case Y -> y = vPos;
            default -> z = vPos;
        }
        return FluidHelper.convertToStill(level.getFluidState(new BlockPos(x, y, z)).getType()).isSame(fluid);
    }
}
