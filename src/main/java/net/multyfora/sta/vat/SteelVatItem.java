package net.multyfora.sta.vat;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.content.equipment.symmetryWand.SymmetryWandItem;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class SteelVatItem extends BlockItem {

    public SteelVatItem(Properties properties) {
        super(SplittheAtom.STEEL_VAT.get(), properties);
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
        if (base == null || base.height() >= SteelVatStructure.MAX_HEIGHT) {
            return;
        }
        BlockPos ringOrigin = base.origin().above(base.height());
        if (pos.getY() != ringOrigin.getY() || !onRing(pos, ringOrigin, base.width())) {
            return;
        }

        List<BlockPos> missing = new ArrayList<>();
        for (BlockPos target : ring(ringOrigin, base.width())) {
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
                return new SteelVatStructure.Shape(controller.getBlockPos(), controller.getWidth(),
                        controller.getHeight());
            }
        }

        int minX = pos.getX() - run(level, pos, Direction.WEST);
        int minZ = pos.getZ() - run(level, pos, Direction.NORTH);
        int width = pos.getX() + run(level, pos, Direction.EAST) - minX + 1;
        int depth = pos.getZ() + run(level, pos, Direction.SOUTH) - minZ + 1;
        if (depth != width || width < SteelVatStructure.MIN_WIDTH || width > SteelVatStructure.MAX_WIDTH) {
            return null;
        }

        BlockPos origin = new BlockPos(minX, pos.getY(), minZ);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos floor = origin.offset(x, 0, z);
                if (!SteelVatStructure.isVat(level, floor) || SteelVatStructure.isVat(level, floor.above())
                        && !onRing(floor.above(), origin.above(), width)) {
                    return null;
                }
            }
        }
        return new SteelVatStructure.Shape(origin, width, 1);
    }

    private static int run(Level level, BlockPos pos, Direction direction) {
        int count = 0;
        BlockPos.MutableBlockPos cursor = pos.mutable();
        while (count <= SteelVatStructure.MAX_WIDTH && SteelVatStructure.isVat(level, cursor.move(direction))) {
            count++;
        }
        return count;
    }

    private static boolean onRing(BlockPos pos, BlockPos ringOrigin, int width) {
        int x = pos.getX() - ringOrigin.getX();
        int z = pos.getZ() - ringOrigin.getZ();
        boolean inside = x >= 0 && z >= 0 && x < width && z < width;
        return inside && (x == 0 || z == 0 || x == width - 1 || z == width - 1);
    }

    private static List<BlockPos> ring(BlockPos ringOrigin, int width) {
        List<BlockPos> cells = new ArrayList<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos cell = ringOrigin.offset(x, 0, z);
                if (onRing(cell, ringOrigin, width)) {
                    cells.add(cell);
                }
            }
        }
        return cells;
    }
}
