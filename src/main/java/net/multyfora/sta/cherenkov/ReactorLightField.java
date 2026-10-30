package net.multyfora.sta.cherenkov;

import java.util.function.DoubleUnaryOperator;

import net.multyfora.sta.vat.SteelVatBlock;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class ReactorLightField {

    static final int MARGIN = 7;
    private static final float AIR_STEP = 0.86F;
    private static final float THROUGH_STEP = 0.7F;
    private static final double SIDEWAYS_KEEP = 0.6D;
    private static final float CUTOFF = 0.004F;

    final BlockPos origin;
    final int sizeX;
    final int sizeY;
    final int sizeZ;
    final float[] values;

    private ReactorLightField(BlockPos origin, int sizeX, int sizeY, int sizeZ) {
        this.origin = origin;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.values = new float[sizeX * sizeY * sizeZ];
    }

    static ReactorLightField compute(ClientLevel level, SteelVatStructure.Shape shape, float[] flux, float surface,
            double coreMid, DoubleUnaryOperator profile) {
        int radius = shape.radius();
        int reach = radius + 1 + MARGIN;
        BlockPos center = shape.center();
        ReactorLightField field = new ReactorLightField(center.offset(-reach, 0, -reach), 2 * reach + 1,
                shape.height() + MARGIN, 2 * reach + 1);
        field.flood(level, shape, flux, surface, coreMid, profile);
        return field;
    }

    private int index(int x, int y, int z) {
        return (y * sizeZ + z) * sizeX + x;
    }

    private void flood(ClientLevel level, SteelVatStructure.Shape shape, float[] flux, float surface,
            double coreMid, DoubleUnaryOperator profile) {
        float[] step = new float[values.length];
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    step[index(x, y, z)] = level.isLoaded(cursor) ? passage(level, cursor) : 0.0F;
                }
            }
        }

        int[] queue = new int[values.length];
        boolean[] queued = new boolean[values.length];
        int head = 0;
        int count = 0;
        int radius = shape.radius();
        int span = 2 * radius + 1;
        int centerX = shape.center().getX() - origin.getX();
        int centerZ = shape.center().getZ() - origin.getZ();
        double coreY = 1.0D + coreMid;
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (!SteelVatStructure.isInterior(dx, dz, radius)) {
                    continue;
                }
                float columnFlux = flux[(dz + radius) * span + dx + radius];
                for (int y = 1; y < shape.height() && y - 0.5F < surface; y++) {
                    int cell = index(centerX + dx, y, centerZ + dz);
                    float source = columnFlux * (float) profile.applyAsDouble(y - 0.5D);
                    if (step[cell] > 0.0F && source > values[cell]) {
                        values[cell] = source;
                        queue[(head + count++) % queue.length] = cell;
                        queued[cell] = true;
                    }
                }
            }
        }

        while (count > 0) {
            int cell = queue[head];
            head = (head + 1) % queue.length;
            count--;
            queued[cell] = false;
            int x = cell % sizeX;
            int z = (cell / sizeX) % sizeZ;
            int y = cell / (sizeX * sizeZ);
            double rx = x - centerX;
            double ry = y + 0.5D - coreY;
            double rz = z - centerZ;
            double radial = Math.sqrt(rx * rx + ry * ry + rz * rz);
            for (Direction direction : Direction.values()) {
                double outward = 1.0D;
                if (radial > 0.75D) {
                    double cos = (direction.getStepX() * rx + direction.getStepY() * ry + direction.getStepZ() * rz)
                            / radial;
                    if (cos < -0.05D) {
                        continue;
                    }
                    outward = SIDEWAYS_KEEP + (1.0D - SIDEWAYS_KEEP) * Math.max(cos, 0.0D);
                }
                int nx = x + direction.getStepX();
                int ny = y + direction.getStepY();
                int nz = z + direction.getStepZ();
                if (nx < 0 || ny < 0 || nz < 0 || nx >= sizeX || ny >= sizeY || nz >= sizeZ) {
                    continue;
                }
                int next = index(nx, ny, nz);
                float lit = (float) (values[cell] * step[next] * outward);
                if (lit > CUTOFF && lit > values[next] * 1.01F) {
                    values[next] = lit;
                    if (!queued[next]) {
                        queued[next] = true;
                        queue[(head + count++) % queue.length] = next;
                    }
                }
            }
        }
    }

    private static float passage(ClientLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || (state.getFluidState().isSource() && !state.blocksMotion())) {
            return AIR_STEP;
        }
        if (state.getBlock() instanceof SteelVatBlock && state.hasProperty(SteelVatBlock.PORT)
                && state.getValue(SteelVatBlock.PORT) != SteelVatStructure.Port.NONE) {
            return 0.0F;
        }
        return state.isSolidRender(level, pos) ? 0.0F : THROUGH_STEP;
    }
}
