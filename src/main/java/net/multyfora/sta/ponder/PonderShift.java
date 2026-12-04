package net.multyfora.sta.ponder;

import net.createmod.ponder.api.scene.PonderStoryBoard;
import net.createmod.ponder.api.scene.PositionUtil;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.api.scene.SelectionUtil;
import net.createmod.ponder.api.scene.VectorUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;

final class PonderShift {

    private PonderShift() {
    }

    static PonderStoryBoard of(String schematic, PonderStoryBoard board) {
        Vec3i shift = PonderLayouts.shift(schematic);
        if (shift.equals(Vec3i.ZERO)) {
            return board;
        }
        return (builder, util) -> board.program(builder, new Shifted(util, shift));
    }

    private record Shifted(SceneBuildingUtil base, Vec3i shift) implements SceneBuildingUtil {

        @Override
        public SelectionUtil select() {
            SelectionUtil select = base.select();
            return new SelectionUtil() {
                @Override
                public Selection everywhere() {
                    return select.everywhere();
                }

                @Override
                public Selection position(int x, int y, int z) {
                    return select.position(x + shift.getX(), y, z + shift.getZ());
                }

                @Override
                public Selection position(BlockPos pos) {
                    return select.position(pos);
                }

                @Override
                public Selection fromTo(int x, int y, int z, int x2, int y2, int z2) {
                    return select.fromTo(x + shift.getX(), y, z + shift.getZ(), x2 + shift.getX(), y2,
                            z2 + shift.getZ());
                }

                @Override
                public Selection fromTo(BlockPos pos1, BlockPos pos2) {
                    return select.fromTo(pos1, pos2);
                }

                @Override
                public Selection column(int x, int z) {
                    return select.column(x + shift.getX(), z + shift.getZ());
                }

                @Override
                public Selection layer(int y) {
                    return select.layer(y);
                }

                @Override
                public Selection layersFrom(int y) {
                    return select.layersFrom(y);
                }

                @Override
                public Selection layers(int y, int height) {
                    return select.layers(y, height);
                }

                @Override
                public Selection cuboid(BlockPos origin, Vec3i size) {
                    return select.cuboid(origin, size);
                }
            };
        }

        @Override
        public VectorUtil vector() {
            VectorUtil vector = base.vector();
            return new VectorUtil() {
                @Override
                public Vec3 centerOf(int x, int y, int z) {
                    return vector.centerOf(x + shift.getX(), y, z + shift.getZ());
                }

                @Override
                public Vec3 centerOf(BlockPos pos) {
                    return vector.centerOf(pos);
                }

                @Override
                public Vec3 topOf(int x, int y, int z) {
                    return vector.topOf(x + shift.getX(), y, z + shift.getZ());
                }

                @Override
                public Vec3 topOf(BlockPos pos) {
                    return vector.topOf(pos);
                }

                @Override
                public Vec3 blockSurface(BlockPos pos, Direction face) {
                    return vector.blockSurface(pos, face);
                }

                @Override
                public Vec3 blockSurface(BlockPos pos, Direction face, float margin) {
                    return vector.blockSurface(pos, face, margin);
                }

                @Override
                public Vec3 of(double x, double y, double z) {
                    return vector.of(x + shift.getX(), y, z + shift.getZ());
                }
            };
        }

        @Override
        public PositionUtil grid() {
            PositionUtil grid = base.grid();
            return new PositionUtil() {
                @Override
                public BlockPos at(int x, int y, int z) {
                    return grid.at(x + shift.getX(), y, z + shift.getZ());
                }

                @Override
                public BlockPos zero() {
                    return grid.zero().offset(shift);
                }
            };
        }
    }
}
