package net.multyfora.sta.heat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;

public class WaterBody {
    private Fluid fluid;
    private int minX;
    private int minY;
    private int minZ;
    private int maxX;
    private int maxY;
    private int maxZ;
    private int blockCount;
    private double temperature;
    private boolean unheatable;
    private long lastValidated = Long.MIN_VALUE;
    private double boilProgress;
    private BlockPos origin;

    public WaterBody(Fluid fluid, AABB bounds, int blockCount, double temperature, boolean unheatable) {
        this(fluid, Mth.floor(bounds.minX), Mth.floor(bounds.minY), Mth.floor(bounds.minZ),
                Mth.floor(bounds.maxX) - 1, Mth.floor(bounds.maxY) - 1, Mth.floor(bounds.maxZ) - 1,
                blockCount, temperature, unheatable);
    }

    public WaterBody(Fluid fluid, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
            int blockCount, double temperature, boolean unheatable) {
        this.fluid = fluid;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        this.blockCount = blockCount;
        this.temperature = temperature;
        this.unheatable = unheatable;
    }

    public Fluid getFluid() {
        return fluid;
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

    public int min(Direction.Axis axis) {
        return switch (axis) {
            case X -> minX;
            case Y -> minY;
            case Z -> minZ;
        };
    }

    public int max(Direction.Axis axis) {
        return switch (axis) {
            case X -> maxX;
            case Y -> maxY;
            case Z -> maxZ;
        };
    }

    public int getBlockCount() {
        return blockCount;
    }

    public double getTemperature() {
        return temperature;
    }

    public double getTemperatureCelsius() {
        return temperature - WaterPhysics.ZERO_CELSIUS;
    }

    public boolean isUnheatable() {
        return unheatable;
    }

    public boolean contains(BlockPos pos) {
        return contains(pos.getX(), pos.getY(), pos.getZ());
    }

    public boolean contains(int x, int y, int z) {
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    public double addHeat(double kelvin, double maxTemperature) {
        if (unheatable || kelvin <= 0.0D) {
            return 0.0D;
        }
        double target = Math.min(maxTemperature, temperature + kelvin);
        double applied = target - temperature;
        temperature = target;
        return applied;
    }

    public double cool(double amount, double ambientTemperature) {
        if (amount <= 0.0D || temperature <= ambientTemperature) {
            return 0.0D;
        }
        double target = Math.max(ambientTemperature, temperature - amount);
        double removed = temperature - target;
        temperature = target;
        return removed;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }

    public long getLastValidated() {
        return lastValidated;
    }

    public boolean wasNeverValidated() {
        return lastValidated == Long.MIN_VALUE;
    }

    public void setLastValidated(long lastValidated) {
        this.lastValidated = lastValidated;
    }

    public boolean isFresh(long now, long interval) {
        return !wasNeverValidated() && now >= lastValidated && now - lastValidated < interval;
    }

    public boolean canBoil() {
        return !unheatable && blockCount > 0 && origin != null;
    }

    public double getBoilProgress() {
        return boilProgress;
    }

    public boolean isBoiling() {
        return boilProgress > 0.0D;
    }

    public double advanceBoil(double step) {
        setBoilProgress(boilProgress + step);
        return boilProgress;
    }

    public void setBoilProgress(double progress) {
        boilProgress = Math.min(Math.max(progress, 0.0D), 1.0D);
    }

    public void cancelBoil() {
        boilProgress = 0.0D;
    }

    public void spendSuperheat(double fraction) {
        double superheat = temperature - HeatTuning.BOILING_POINT;
        if (superheat <= 0.0D || fraction <= 0.0D) {
            return;
        }
        temperature = Math.max(HeatTuning.BOILING_POINT, temperature - superheat * fraction);
    }

    public BlockPos getOrigin() {
        return origin;
    }

    public void setOrigin(BlockPos origin) {
        this.origin = origin == null ? null : origin.immutable();
    }

    public boolean encloses(WaterBody other) {
        return minX <= other.minX && maxX >= other.maxX
                && minY <= other.minY && maxY >= other.maxY
                && minZ <= other.minZ && maxZ >= other.maxZ;
    }
}
