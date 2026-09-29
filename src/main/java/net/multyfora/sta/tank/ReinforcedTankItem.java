package net.multyfora.sta.tank;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.equipment.symmetryWand.SymmetryWandItem;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;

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

public class ReinforcedTankItem extends BlockItem {

    public ReinforcedTankItem(Properties properties) {
        super(SplittheAtom.REINFORCED_TANK.get(), properties);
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
        if (player == null || player.isShiftKeyDown()) {
            return;
        }
        Direction face = ctx.getClickedFace();
        if (!face.getAxis().isVertical()) {
            return;
        }

        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockPos placedOn = pos.relative(face.getOpposite());
        if (!FluidTankBlock.isTank(level.getBlockState(placedOn))) {
            return;
        }
        if (SymmetryWandItem.presentInHotbar(player)) {
            return;
        }

        FluidTankBlockEntity at = ConnectivityHandler.partAt(
                SplittheAtom.REINFORCED_TANK_ENTITY.get(), level, placedOn);
        if (at == null) {
            return;
        }
        FluidTankBlockEntity controller = at.getControllerBE();
        if (controller == null || controller.getWidth() == 1) {
            return;
        }

        int width = controller.getWidth();
        BlockPos start = face == Direction.DOWN
                ? controller.getBlockPos().below()
                : controller.getBlockPos().above(controller.getHeight());
        if (start.getY() != pos.getY()) {
            return;
        }

        int toPlace = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockState state = level.getBlockState(start.offset(x, 0, z));
                if (FluidTankBlock.isTank(state)) {
                    continue;
                }
                if (!state.canBeReplaced()) {
                    return;
                }
                toPlace++;
            }
        }

        ItemStack stack = ctx.getItemInHand();
        if (!player.isCreative() && stack.getCount() < toPlace) {
            return;
        }

        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos target = start.offset(x, 0, z);
                if (FluidTankBlock.isTank(level.getBlockState(target))) {
                    continue;
                }
                player.getPersistentData().putBoolean("SilenceTankSound", true);
                super.place(BlockPlaceContext.at(ctx, target, face));
                player.getPersistentData().remove("SilenceTankSound");
            }
        }
    }
}
