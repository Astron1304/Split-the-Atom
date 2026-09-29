package net.multyfora.sta.heat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.simibubi.create.foundation.fluid.FluidHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

public class WaterBodySearch {
    public enum Status {

        RUNNING,

        COMPLETE,

        TOO_LARGE,

        DEFERRED
    }

    private static final Direction[] DIRECTIONS = Direction.values();

    private final ServerLevel level;
    private final BlockPos rootPos;
    private final int maxRange;
    private final int maxBlocks;
    private final int maxRangeSq;
    private final Set<BlockPos> visited = new HashSet<>();
    private final Deque<BlockPos> frontier = new ArrayDeque<>();
    private final boolean collecting;
    private final List<BlockPos> water;

    private Fluid fluid;
    private int blockCount;
    private int minX;
    private int minY;
    private int minZ;
    private int maxX;
    private int maxY;
    private int maxZ;

    private Status status = Status.RUNNING;

    private WaterBodySearch(ServerLevel level, BlockPos rootPos, int maxRange, int maxBlocks,
            boolean collecting) {
        this.level = level;
        this.rootPos = rootPos.immutable();
        this.maxRange = maxRange;
        this.maxBlocks = maxBlocks;
        this.maxRangeSq = maxRange * maxRange;
        this.collecting = collecting;
        this.water = collecting ? new ArrayList<>(Math.min(maxBlocks, 1024)) : List.of();
        this.frontier.add(this.rootPos);
    }

    public static WaterBodySearch begin(ServerLevel level, BlockPos rootPos, int maxRange, int maxBlocks) {
        return new WaterBodySearch(level, rootPos, maxRange, maxBlocks, false);
    }

    public static WaterBodySearch beginCollecting(ServerLevel level, BlockPos rootPos, int maxRange,
            int maxBlocks) {
        return new WaterBodySearch(level, rootPos, maxRange, maxBlocks, true);
    }

    public List<BlockPos> getWaterBlocks() {
        return water;
    }

    public Status getStatus() {
        return status;
    }

    public boolean isDone() {
        return status != Status.RUNNING;
    }

    public Fluid getFluid() {
        return fluid;
    }

    public int getBlockCount() {
        return blockCount;
    }

    public boolean isUnheatable() {
        return status == Status.TOO_LARGE;
    }

    public BlockPos getRootPos() {
        return rootPos;
    }

    public AABB getBounds() {
        return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
    }

    public int getMinX() {
        return minX;
    }

    public int getMinY() {
        return minY;
    }

    public int getMinZ() {
        return minZ;
    }

    public int getMaxX() {
        return maxX;
    }

    public int getMaxY() {
        return maxY;
    }

    public int getMaxZ() {
        return maxZ;
    }

    public Status step(int budget) {
        if (status != Status.RUNNING) {
            return status;
        }

        if (fluid == null) {
            FluidState rootState = level.getFluidState(rootPos);
            if (rootState.isEmpty()) {

                status = Status.COMPLETE;
                return status;
            }
            fluid = FluidHelper.convertToStill(rootState.getType());
            minX = maxX = rootPos.getX();
            minY = maxY = rootPos.getY();
            minZ = maxZ = rootPos.getZ();
        }

        for (int i = 0; i < budget && !frontier.isEmpty(); i++) {
            BlockPos current = frontier.poll();
            if (current == null) {
                break;
            }
            if (!visited.add(current)) {
                continue;
            }
            if (!level.isLoaded(current)) {
                reset();
                status = Status.DEFERRED;
                return status;
            }

            FluidState state = level.getFluidState(current);
            if (state.isEmpty() || !FluidHelper.convertToStill(state.getType()).isSame(fluid)) {
                continue;
            }

            blockCount++;
            growBounds(current);
            if (collecting) {
                water.add(current);
            }

            for (Direction side : DIRECTIONS) {
                BlockPos offset = current.relative(side);
                if (visited.contains(offset)) {
                    continue;
                }
                if (offset.distSqr(rootPos) > maxRangeSq) {
                    continue;
                }
                if (!level.isLoaded(offset)) {
                    reset();
                    status = Status.DEFERRED;
                    return status;
                }

                FluidState nextState = level.getFluidState(offset);
                if (nextState.isEmpty()) {
                    continue;
                }

                if (side == Direction.UP
                        && nextState.getType() == FluidHelper.convertToFlowing(nextState.getType())
                        && rootPos.getY() != offset.getY()) {
                    continue;
                }

                frontier.add(offset);
            }

            if (blockCount > maxBlocks) {
                status = Status.TOO_LARGE;
                return status;
            }
        }

        if (frontier.isEmpty()) {
            status = Status.COMPLETE;
        }
        return status;
    }

    public WaterBody toBody(double temperature) {
        WaterBody body = new WaterBody(fluid, minX, minY, minZ, maxX, maxY, maxZ, blockCount, temperature,
                isUnheatable());
        body.setOrigin(rootPos);
        return body;
    }

    private void growBounds(BlockPos pos) {
        minX = Math.min(minX, pos.getX());
        minY = Math.min(minY, pos.getY());
        minZ = Math.min(minZ, pos.getZ());
        maxX = Math.max(maxX, pos.getX());
        maxY = Math.max(maxY, pos.getY());
        maxZ = Math.max(maxZ, pos.getZ());
    }

    private void reset() {
        visited.clear();
        frontier.clear();
        if (collecting) {
            water.clear();
        }
        frontier.add(rootPos);
        blockCount = 0;
        fluid = null;
        minX = maxX = rootPos.getX();
        minY = maxY = rootPos.getY();
        minZ = maxZ = rootPos.getZ();
    }
}
