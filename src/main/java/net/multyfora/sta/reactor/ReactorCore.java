package net.multyfora.sta.reactor;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.fuel.Burnup;
import net.multyfora.sta.fuel.FuelRodBlock;
import net.multyfora.sta.fuel.FuelRodBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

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

        public Snapshot scaled(double factor) {
            List<Column> boosted = new ArrayList<>(columns.size());
            for (Column column : columns) {
                boosted.add(new Column(column.dx(), column.dz(), column.bottom(), column.top(),
                        (float) (column.density() * factor)));
            }
            return new Snapshot(power * factor, List.copyOf(boosted));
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

    public record Rod(BlockPos pos, FuelRodBlockEntity entity, double power, double free, double rated,
            double cover) {
    }

    public record Survey(Snapshot snapshot, List<Rod> rods, double free, double multiplication) {

        public static final Survey EMPTY = new Survey(Snapshot.IDLE, List.of(), 0.0D, 0.0D);

        public double held() {
            return free <= 0.0D ? 0.0D : Math.max(0.0D, 1.0D - snapshot.power() / free);
        }
    }

    public static Survey survey(Level level, SteelVatStructure.Shape shape, double surfaceY) {
        return scan(level, shape, surfaceY, true);
    }

    public static Snapshot showcase(Level level, SteelVatStructure.Shape shape, double surfaceY) {
        return scan(level, shape, surfaceY, false).snapshot();
    }

    private static Survey scan(Level level, SteelVatStructure.Shape shape, double surfaceY, boolean live) {
        BlockPos center = shape.center();
        int radius = shape.radius();
        int floor = center.getY() + 1;
        int ceiling = center.getY() + shape.height();

        MovingControlRods moving = live ? MovingControlRods.within(level, shape.bounds()) : MovingControlRods.NONE;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        double total = 0.0D;
        double free = 0.0D;
        double bare = 0.0D;
        List<Column> columns = new ArrayList<>();
        List<Rod> rods = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (!shape.isInterior(dx, dz)) {
                    continue;
                }
                double columnPower = 0.0D;
                int bottom = Integer.MAX_VALUE;
                int top = Integer.MIN_VALUE;
                for (int y = floor; y < ceiling; y++) {
                    cursor.set(center.getX() + dx, y, center.getZ() + dz);
                    if (!(level.getBlockState(cursor).getBlock() instanceof FuelRodBlock)) {
                        continue;
                    }
                    FuelRodBlockEntity rod = level.getBlockEntity(cursor) instanceof FuelRodBlockEntity found ? found
                            : null;
                    double cover = Mth.clamp(surfaceY - y, 0.0D, 1.0D);
                    double multiplication = 1.0D + ReactorTuning.NEIGHBOUR_MULTIPLICATION * neighbours(level, cursor);
                    Float enrichment = rod == null ? null : rod.getEnrichment();
                    double rated = ReactorTuning.ROD_POWER * ReactorTuning.enrichmentFactor(enrichment) * multiplication;
                    double fuelLeft = rod == null ? 1.0D : Burnup.fuelLeft(rod.getBurnup());
                    double unabsorbed = rated * fuelLeft * cover;
                    double absorbed = live ? Math.min(1.0D, absorption(level, cursor, moving)) : 0.0D;
                    double power = unabsorbed * (1.0D - absorbed);
                    if (rod != null) {
                        rods.add(new Rod(cursor.immutable(), rod, power, unabsorbed, rated, cover));
                    }
                    free += unabsorbed;
                    bare += ReactorTuning.ROD_POWER * fuelLeft * cover;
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
        Snapshot snapshot = total > 0.0D ? new Snapshot(total, List.copyOf(columns)) : Snapshot.IDLE;
        return new Survey(snapshot, List.copyOf(rods), free, bare > 0.0D ? free / bare : 0.0D);
    }

    private static int neighbours(Level level, BlockPos pos) {
        int fuel = 0;
        for (int[] side : SIDES) {
            if (level.getBlockState(pos.offset(side[0], 0, side[1])).getBlock() instanceof FuelRodBlock) {
                fuel++;
            }
        }
        for (int[] corner : CORNERS) {
            if (level.getBlockState(pos.offset(corner[0], 0, corner[1])).getBlock() instanceof FuelRodBlock) {
                fuel++;
            }
        }
        return fuel;
    }

    private static double absorption(Level level, BlockPos pos, MovingControlRods moving) {
        double absorbed = 0.0D;
        for (int[] side : SIDES) {
            absorbed += ReactorTuning.CONTROL_ABSORPTION_SIDE * controlRod(level, pos.offset(side[0], 0, side[1]),
                    moving);
        }
        for (int[] corner : CORNERS) {
            absorbed += ReactorTuning.CONTROL_ABSORPTION_CORNER
                    * controlRod(level, pos.offset(corner[0], 0, corner[1]), moving);
        }
        return absorbed;
    }

    private static double controlRod(Level level, BlockPos pos, MovingControlRods moving) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof FuelRodBlock) {
            return 0.0D;
        }
        return state.getBlock() instanceof ControlRodBlock ? 1.0D : moving.at(pos);
    }
}
