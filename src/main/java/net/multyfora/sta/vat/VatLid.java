package net.multyfora.sta.vat;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.contraptions.Contraption;

import net.multyfora.sta.reactor.ControlRodGuideBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

public final class VatLid {

    private VatLid() {
    }

    @Nullable
    public static SteelVatStructure.Shape lidOf(Level level, BlockPos pos) {
        if (!(level.getBlockState(pos).getBlock() instanceof SteelVatBlock)
                || !(level.getBlockEntity(pos) instanceof SteelVatBlockEntity vat)) {
            return null;
        }
        SteelVatStructure.Shape shape = vat.getShape();
        if (shape == null || !shape.closed() || pos.getY() != shape.center().getY() + shape.height()) {
            return null;
        }
        return shape.inFootprint(pos.getX() - shape.center().getX(), pos.getZ() - shape.center().getZ()) ? shape
                : null;
    }

    public static boolean loose(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof SteelVatBlock
                && level.getBlockEntity(pos) instanceof SteelVatBlockEntity vat && vat.isLooseLid();
    }

    public static boolean isLid(Level level, BlockPos pos) {
        return lidOf(level, pos) != null || loose(level, pos);
    }

    public static boolean sameLid(Level level, BlockPos a, BlockPos b) {
        if (a.getY() != b.getY()) {
            return false;
        }
        SteelVatStructure.Shape lid = lidOf(level, a);
        return lid != null ? lid.equals(lidOf(level, b)) : loose(level, a) && loose(level, b);
    }

    public static void markLifted(Level level, BlockPos pos, CompoundTag nbt) {
        if (nbt != null) {
            nbt.putBoolean(SteelVatBlockEntity.KEY_LOOSE_LID, true);
        }
        if (level.getBlockEntity(pos) instanceof SteelVatBlockEntity vat) {
            vat.lidLifted();
        }
    }

    public static boolean lifting(Contraption contraption, Level level, BlockPos pos) {
        if (!isLid(level, pos)) {
            return false;
        }
        if (!(level.getBlockState(pos).getBlock() instanceof ControlRodGuideBlock) || pos.equals(contraption.anchor)) {
            return true;
        }
        Map<BlockPos, StructureBlockInfo> blocks = contraption.getBlocks();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(side);
            StructureBlockInfo captured = blocks.get(next.subtract(contraption.anchor));
            if (captured != null && captured.state().getBlock() instanceof SteelVatBlock && sameLid(level, pos, next)) {
                return true;
            }
        }
        return false;
    }

    public static Boolean attached(Contraption contraption, Level level, BlockPos pos, BlockPos neighbour,
            BlockState neighbourState) {
        if (pos.getY() == neighbour.getY()) {
            if (neighbourState.getBlock() instanceof SteelVatBlock && sameLid(level, pos, neighbour)
                    && lifting(contraption, level, pos)) {
                return true;
            }
            return null;
        }
        if (neighbour.getY() < pos.getY() && ControlRodGuideBlock.holdsRod(level.getBlockState(pos))
                && lifting(contraption, level, pos)) {
            return false;
        }
        return null;
    }
}
