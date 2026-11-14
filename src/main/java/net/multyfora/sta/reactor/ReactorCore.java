package net.multyfora.sta.reactor;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.fuel.FuelRodBlock;
import net.multyfora.sta.fuel.FuelRodBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

public final class ReactorCore {

    private static final int[][] SIDES = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
    private static final int[][] CORNERS = { { 1, 1 }, { 1, -1 }, { -1, 1 }, { -1, -1 } };

    private ReactorCore() {
    }

    public record Column(int dx, int dz, int bottom, int top, float density) {
    }

    public record Snapshot(double power, List<Column> columns) {

        public static final Snapshot IDLE = new Snapshot(0.0D, List.of());

        private static final String KEY_POWER = "CorePower";
        private static final String KEY_COLUMNS = "CoreColumns";
        private static final int FIELDS = 5;

        public boolean active() {
            return power > 0.0D;
        }

        public void write(CompoundTag tag) {
            if (!active()) {
                return;
            }
            tag.putDouble(KEY_POWER, power);
            int[] packed = new int[columns.size() * FIELDS];
            for (int i = 0; i < columns.size(); i++) {
                Column column = columns.get(i);
                packed[i * FIELDS] = column.dx();
                packed[i * FIELDS + 1] = column.dz();
                packed[i * FIELDS + 2] = column.bottom();
                packed[i * FIELDS + 3] = column.top();
                packed[i * FIELDS + 4] = Math.round(column.density() * 1000.0F);
            }
            tag.putIntArray(KEY_COLUMNS, packed);
        }

        public static Snapshot read(CompoundTag tag) {
            double power = tag.getDouble(KEY_POWER);
            if (power <= 0.0D) {
                return IDLE;
            }
            int[] packed = tag.getIntArray(KEY_COLUMNS);
            List<Column> columns = new ArrayList<>();
            for (int i = 0; i + FIELDS <= packed.length; i += FIELDS) {
                columns.add(new Column(packed[i], packed[i + 1], packed[i + 2], packed[i + 3],
                        packed[i + 4] / 1000.0F));
            }
            return new Snapshot(power, List.copyOf(columns));
        }
    }

    public static Snapshot scan(Level level, SteelVatStructure.Shape shape, double surfaceY) {
        BlockPos center = shape.center();
        int radius = shape.radius();
        int floor = center.getY() + 1;
        int ceiling = center.getY() + shape.height();
        if (surfaceY <= floor) {
            return Snapshot.IDLE;
        }

        MovingControlRods moving = MovingControlRods.within(level, shape.bounds());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        double total = 0.0D;
        List<Column> columns = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (!SteelVatStructure.isInterior(dx, dz, radius)) {
                    continue;
                }
                double columnPower = 0.0D;
                int bottom = Integer.MAX_VALUE;
                int top = Integer.MIN_VALUE;
                for (int y = floor; y < ceiling; y++) {
                    double cover = Mth.clamp(surfaceY - y, 0.0D, 1.0D);
                    if (cover <= 0.0D) {
                        break;
                    }
                    cursor.set(center.getX() + dx, y, center.getZ() + dz);
                    double power = rodPower(level, cursor, cover, moving);
                    if (level.getBlockEntity(cursor) instanceof FuelRodBlockEntity rod) {
                        rod.irradiate(power / ReactorTuning.ROD_POWER, ReactorTuning.SCAN_INTERVAL);
                    }
                    if (power <= 0.0D) {
                        continue;
                    }
                    columnPower += power;
                    bottom = Math.min(bottom, y - floor);
                    top = Math.max(top, y - floor + 1);
                }
                if (columnPower > 0.0D) {
                    total += columnPower;
                    columns.add(new Column(dx, dz, bottom, top,
                            (float) (columnPower / ReactorTuning.ROD_POWER / (top - bottom))));
                }
            }
        }
        return total > 0.0D ? new Snapshot(total, List.copyOf(columns)) : Snapshot.IDLE;
    }

    private static double rodPower(Level level, BlockPos pos, double cover, MovingControlRods moving) {
        if (!(level.getBlockState(pos).getBlock() instanceof FuelRodBlock)) {
            return 0.0D;
        }
        int fuel = 0;
        double absorbed = 0.0D;
        for (int[] side : SIDES) {
            BlockPos next = pos.offset(side[0], 0, side[1]);
            if (level.getBlockState(next).getBlock() instanceof FuelRodBlock) {
                fuel++;
            } else {
                absorbed += ReactorTuning.CONTROL_ABSORPTION_SIDE * controlRod(level, next, moving);
            }
        }
        for (int[] corner : CORNERS) {
            BlockPos next = pos.offset(corner[0], 0, corner[1]);
            if (level.getBlockState(next).getBlock() instanceof FuelRodBlock) {
                fuel++;
            } else {
                absorbed += ReactorTuning.CONTROL_ABSORPTION_CORNER * controlRod(level, next, moving);
            }
        }
        if (absorbed >= 1.0D) {
            return 0.0D;
        }
        Float enrichment = level.getBlockEntity(pos) instanceof FuelRodBlockEntity rod ? rod.getEnrichment() : null;
        return ReactorTuning.ROD_POWER * ReactorTuning.enrichmentFactor(enrichment) * cover
                * (1.0D + ReactorTuning.NEIGHBOUR_MULTIPLICATION * fuel) * (1.0D - absorbed);
    }

    private static double controlRod(Level level, BlockPos pos, MovingControlRods moving) {
        return level.getBlockState(pos).getBlock() instanceof ControlRodBlock ? 1.0D : moving.at(pos);
    }
}
