package net.multyfora.sta.vat;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.content.equipment.symmetryWand.SymmetryWandItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class SteelVatItem extends BlockItem {

    public SteelVatItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext ctx) {
        InteractionResult result = super.place(ctx);
        if (!result.consumesAction()) {
            return result;
        }
        tryMultiPlace(ctx);
        return result;
    }

    private void tryMultiPlace(BlockPlaceContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || player.isShiftKeyDown() || ctx.getClickedFace() != Direction.UP) {
            return;
        }
        if (SymmetryWandItem.presentInHotbar(player)) {
            return;
        }

        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockPos placedOn = pos.below();
        if (!SteelVatStructure.isVat(level, placedOn)) {
            return;
        }
        SteelVatStructure.Shape base = baseUnder(level, placedOn);
        if (base == null || base.closed() || base.height() >= SteelVatStructure.MAX_HEIGHT) {
            return;
        }
        BlockPos ringCenter = base.center().above(base.height());
        if (pos.getY() != ringCenter.getY() || !onRing(pos, ringCenter, base.radius())) {
            return;
        }

        List<BlockPos> missing = new ArrayList<>();
        for (BlockPos target : ring(ringCenter, base.radius())) {
            BlockState state = level.getBlockState(target);
            if (SteelVatStructure.isVat(level, target)) {
                continue;
            }
            if (!state.canBeReplaced()) {
                return;
            }
            missing.add(target);
        }

        ItemStack stack = ctx.getItemInHand();
        if (!player.isCreative() && stack.getCount() < missing.size()) {
            return;
        }
        for (BlockPos target : missing) {
            super.place(BlockPlaceContext.at(ctx, target, Direction.UP));
        }
    }

    private static SteelVatStructure.Shape baseUnder(Level level, BlockPos pos) {
        if (SteelVatStructure.vatAt(level, pos) instanceof SteelVatBlockEntity part) {
            SteelVatBlockEntity controller = part.getControllerBE();
            if (controller != null) {
                return controller.getShape();
            }
        }

        SteelVatStructure.Layer top = SteelVatStructure.layerAt(level, pos);
        if (top == null) {
            return null;
        }
        SteelVatStructure.Layer layer = top;
        int height = 1;
        while (!layer.full()) {
            if (++height > SteelVatStructure.MAX_HEIGHT) {
                return null;
            }
            BlockPos wallBelow = layer.center().offset(-layer.radius() - 1, -1, 0);
            layer = SteelVatStructure.isVat(level, wallBelow) ? SteelVatStructure.layerAt(level, wallBelow) : null;
            if (layer == null || layer.radius() != top.radius()
                    || layer.center().getX() != top.center().getX() || layer.center().getZ() != top.center().getZ()) {
                return null;
            }
        }
        return new SteelVatStructure.Shape(layer.center(), top.radius(), height);
    }

    private static boolean onRing(BlockPos pos, BlockPos ringCenter, int radius) {
        return SteelVatStructure.isWall(pos.getX() - ringCenter.getX(), pos.getZ() - ringCenter.getZ(), radius);
    }

    private static List<BlockPos> ring(BlockPos ringCenter, int radius) {
        List<BlockPos> cells = new ArrayList<>();
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                if (SteelVatStructure.isWall(dx, dz, radius)) {
                    cells.add(ringCenter.offset(dx, 0, dz));
                }
            }
        }
        return cells;
    }
}
