package net.multyfora.sta.instrument;

import java.util.Locale;
import java.util.Map;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.VoxelShape;

public enum InstrumentType {
    SCREEN(3, InstrumentShapes.horizontal(new double[] {0, 1, 11, 16, 15, 16}, new double[] {0, 15, 9, 16, 16, 12}),
            InstrumentShapes.horizontal(new double[] {0, 1, 14, 16, 15, 16})),
    GAUGE(2, InstrumentShapes.horizontal(new double[] {1, 1, 12, 15, 15, 16}),
            InstrumentShapes.horizontal(new double[] {1, 1, 14, 15, 15, 16})),
    METER(2, InstrumentShapes.horizontal(new double[] {3, 0, 12, 13, 16, 16}),
            InstrumentShapes.horizontal(new double[] {3, 0, 14, 13, 16, 16})),
    LAMP(2, InstrumentShapes.horizontal(new double[] {3, 3, 9, 13, 13, 16}),
            InstrumentShapes.horizontal(new double[] {3, 3, 11, 13, 13, 16})),
    ANNUNCIATOR(2, InstrumentShapes.horizontal(new double[] {0, 0, 12, 16, 16, 16}),
            InstrumentShapes.horizontal(new double[] {0, 0, 14, 16, 16, 16})),
    LID_MONITOR(2, InstrumentShapes.horizontal(new double[] {0, 0, 12, 16, 16, 16}),
            InstrumentShapes.horizontal(new double[] {0, 0, 14, 16, 16, 16}));

    public static final int TILES = 6;

    private final int flatShift;
    private final Map<Direction, VoxelShape> shapes;
    private final Map<Direction, VoxelShape> flatShapes;

    InstrumentType(int flatShift, Map<Direction, VoxelShape> shapes, Map<Direction, VoxelShape> flatShapes) {
        this.flatShift = flatShift;
        this.shapes = shapes;
        this.flatShapes = flatShapes;
    }

    public VoxelShape shape(Direction facing, boolean flat) {
        return (flat ? flatShapes : shapes).get(facing);
    }

    public int flatShift() {
        return flatShift;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean emitsLight() {
        return this == LAMP || this == ANNUNCIATOR || this == LID_MONITOR;
    }

    public boolean analog() {
        return this == GAUGE || this == METER;
    }
}
