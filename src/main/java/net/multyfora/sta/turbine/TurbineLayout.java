package net.multyfora.sta.turbine;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ByteArrayTag;

public record TurbineLayout(BlockPos chest, Direction flow, List<TurbinePart> parts) {

    public record CasingCell(BlockPos pos, Direction towardAxis, boolean corner) {
    }

    public TurbineLayout {
        parts = List.copyOf(parts);
    }

    public int length() {
        return parts.size();
    }

    public TurbinePart partAt(int index) {
        return parts.get(index);
    }

    public TurbineSize size() {
        return TurbineSize.of(parts);
    }

    public int radius(int index) {
        TurbinePart part = parts.get(index);
        if (part.blading()) {
            return part.bladeRadius();
        }
        return parts.get(index == 0 ? 1 : index - 1).bladeRadius();
    }

    public BlockPos axial(int index) {
        return chest.relative(flow, index);
    }

    public BlockPos hood() {
        return axial(length() - 1);
    }

    public BlockPos inletPort() {
        return chest.above(radius(0) + 1);
    }

    public BlockPos exhaustPort() {
        return hood().below(radius(length() - 1) + 1);
    }

    public BlockPos shaftOutput() {
        return hood().relative(flow);
    }

    public Direction across() {
        return flow.getClockWise();
    }

    public int blading() {
        return length() - 2;
    }

    public List<CasingCell> casingCells() {
        List<CasingCell> cells = new ArrayList<>();
        Direction across = across();
        for (int i = 0; i < length(); i++) {
            int radius = radius(i);
            BlockPos centre = axial(i);
            for (int side = -radius; side <= radius; side++) {
                for (int up = -radius; up <= radius; up++) {
                    if (!TurbinePart.inCasing(radius, side, up)) {
                        continue;
                    }
                    Direction toward = up != 0 ? (up > 0 ? Direction.DOWN : Direction.UP)
                            : (side > 0 ? across.getOpposite() : across);
                    cells.add(new CasingCell(centre.relative(across, side).above(up), toward,
                            TurbinePart.corner(radius, side, up)));
                }
            }
        }
        return cells;
    }

    public ByteArrayTag writeParts() {
        byte[] bytes = new byte[parts.size()];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) parts.get(i).ordinal();
        }
        return new ByteArrayTag(bytes);
    }

    public static List<TurbinePart> readParts(byte[] bytes) {
        List<TurbinePart> parts = new ArrayList<>();
        TurbinePart[] all = TurbinePart.values();
        for (byte b : bytes) {
            if (b >= 0 && b < all.length) {
                parts.add(all[b]);
            }
        }
        return parts;
    }
}
