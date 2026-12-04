package net.multyfora.sta.reactor;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class LidLaunch {

    private static final int ROD_REACH = 64;

    private LidLaunch() {
    }

    public static double speedFor(float power) {
        return Mth.clamp(6.0D + 2.5D * power, 8.0D, 40.0D);
    }

    public static double spinFor(float power) {
        return Mth.clamp(0.8D + 0.15D * power, 0.8D, 3.0D);
    }

    public static Set<BlockPos> blocks(ServerLevel level, BlockPos vat, SteelVatStructure.Shape shape) {
        int lidY = vat.getY() + shape.height();
        Set<BlockPos> found = new LinkedHashSet<>();
        for (int dx = -shape.radius(); dx <= shape.radius(); dx++) {
            for (int dz = -shape.radius(); dz <= shape.radius(); dz++) {
                if (!shape.isInterior(dx, dz)) {
                    continue;
                }
                BlockPos cell = new BlockPos(vat.getX() + dx, lidY, vat.getZ() + dz);
                if (!movable(level, cell)) {
                    continue;
                }
                found.add(cell);
                for (int step = 1; step <= ROD_REACH; step++) {
                    BlockPos up = cell.above(step);
                    if (!(level.getBlockState(up).getBlock() instanceof ControlRodBlock)) {
                        break;
                    }
                    found.add(up);
                }
                for (int step = 1; step <= ROD_REACH && lidY - step > vat.getY(); step++) {
                    BlockPos down = cell.below(step);
                    if (!(level.getBlockState(down).getBlock() instanceof ControlRodBlock)) {
                        break;
                    }
                    found.add(down);
                }
            }
        }
        return found;
    }

    private static boolean movable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && state.getFluidState().isEmpty() && state.getDestroySpeed(level, pos) >= 0.0F;
    }

    @Nullable
    public static UUID fly(ServerLevel level, BlockPos vat, Set<BlockPos> blocks, double speed, double spin,
            RandomSource random) {
        if (!SableCompat.loaded() || blocks.isEmpty()) {
            return null;
        }
        double angle = random.nextDouble() * Mth.TWO_PI;
        Vec3 velocity = new Vec3(Math.cos(angle) * speed * 0.12D, speed, Math.sin(angle) * speed * 0.12D);
        double axis = angle + Math.PI / 2.0D + (random.nextDouble() - 0.5D) * 0.6D;
        Vec3 torque = new Vec3(Math.cos(axis), (random.nextDouble() - 0.5D) * 0.3D, Math.sin(axis)).normalize()
                .scale(spin);
        BlockPos anchor = blocks.iterator().next();
        BlockPos centre = new BlockPos(vat.getX(), anchor.getY(), vat.getZ());
        return SableCompat.launch(level, blocks.contains(centre) ? centre : anchor, blocks, velocity, torque);
    }
}
