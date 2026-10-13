package net.multyfora.sta.condenser;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

public class CondenserBlock extends Block implements IWrenchable, IBE<CondenserBlockEntity> {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public CondenserBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    public static CondenserBlock create() {
        return new CondenserBlock(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState placedOn = context.getLevel().getBlockState(context.getClickedPos()
                .relative(context.getClickedFace().getOpposite()));
        if (placedOn.getBlock() instanceof CondenserBlock
                && (context.getPlayer() == null || !context.getPlayer().isShiftKeyDown())) {
            return defaultBlockState().setValue(FACING, placedOn.getValue(FACING));
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (oldState.getBlock() == state.getBlock() || movedByPiston) {
            return;
        }
        withBlockEntityDo(level, pos, CondenserBlockEntity::queueConnectivityUpdate);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
            BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide) {
            return;
        }
        withBlockEntityDo(level, pos, CondenserBlockEntity::queueConnectivityUpdate);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (state.hasBlockEntity() && (state.getBlock() != newState.getBlock() || !newState.hasBlockEntity())) {
            if (level.getBlockEntity(pos) instanceof CondenserBlockEntity condenser) {
                condenser.onPartRemoved(movedByPiston);
            }
            level.removeBlockEntity(pos);
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            BlockState flipped = state.setValue(FACING, state.getValue(FACING).getOpposite());
            level.setBlock(context.getClickedPos(), flipped, Block.UPDATE_ALL);
            withBlockEntityDo(level, context.getClickedPos(), CondenserBlockEntity::queueConnectivityUpdate);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Class<CondenserBlockEntity> getBlockEntityClass() {
        return CondenserBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CondenserBlockEntity> getBlockEntityType() {
        return SplittheAtom.CONDENSER_ENTITY.get();
    }
}
