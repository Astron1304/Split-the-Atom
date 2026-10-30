package net.multyfora.sta.turbine;

import org.jetbrains.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class TurbineCapItem extends BlockItem {

    public TurbineCapItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        BlockPos spot = capSpot(context);
        return spot == null ? context : BlockPlaceContext.at(context, spot, context.getClickedFace());
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        Player player = context.getPlayer();
        if (!result.consumesAction() && player != null && !context.getLevel().isClientSide) {
            player.displayClientMessage(Component.translatable(capSpot(context) != null
                    ? "sta.turbine.cap_obstructed"
                    : "sta.turbine.cap_needs_casing").withStyle(ChatFormatting.GOLD), true);
        }
        return result;
    }

    @Nullable
    private static BlockPos capSpot(BlockPlaceContext context) {
        Level level = context.getLevel();
        Direction face = context.getClickedFace();
        BlockPos hit = context.replacingClickedOnBlock() ? context.getClickedPos()
                : context.getClickedPos().relative(face.getOpposite());
        BlockPos turbine = turbineAt(level, hit);
        if (turbine == null) {
            return null;
        }
        BlockState state = level.getBlockState(turbine);
        if (state.getValue(SmallTurbineBlock.AXIS) != face.getAxis()
                || state.getValue(SmallTurbineBlock.CASING) == TurbineCasing.NONE) {
            return null;
        }
        BlockPos spot = turbine.relative(face);
        return level.getBlockState(spot).canBeReplaced(context) ? spot : null;
    }

    @Nullable
    private static BlockPos turbineAt(Level level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof SmallTurbineBlock) {
            return pos;
        }
        if (level.getBlockEntity(pos) instanceof TurbineCasingStructuralBlockEntity structure) {
            BlockPos master = structure.getMaster();
            if (master != null && level.getBlockState(master).getBlock() instanceof SmallTurbineBlock) {
                return master;
            }
        }
        return null;
    }
}
