package net.multyfora.sta.radiation;

import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public final class ReactorContainment {

    private ReactorContainment() {
    }

    public static boolean sealed(Level level, BlockPos pos) {
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int i = 0; i <= SteelVatStructure.MAX_HEIGHT; i++) {
            cursor.move(0, -1, 0);
            if (!level.isLoaded(cursor)) {
                return false;
            }
            if (level.getBlockEntity(cursor) instanceof SteelVatBlockEntity vat) {
                SteelVatStructure.Shape shape = vat.getShape();
                if (shape == null || !shape.closed()) {
                    return false;
                }
                BlockPos center = shape.center();
                int layer = pos.getY() - center.getY();
                return layer > 0 && layer < shape.height() && SteelVatStructure.isInterior(
                        pos.getX() - center.getX(), pos.getZ() - center.getZ(), shape.radius());
            }
        }
        return false;
    }
}
