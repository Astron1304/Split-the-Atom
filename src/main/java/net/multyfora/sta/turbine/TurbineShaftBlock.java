package net.multyfora.sta.turbine;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class TurbineShaftBlock extends HorizontalKineticBlock implements TurbinePartBlock {

    private final TurbinePart part;

    protected TurbineShaftBlock(TurbinePart part, Properties properties) {
        super(properties);
        this.part = part;
        registerDefaultState(defaultBlockState().setValue(ASSEMBLED, false));
    }

    @Override
    public TurbinePart part() {
        return part;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(ASSEMBLED));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, TurbinePartBlock.placementFlow(context));
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (state.getValue(ASSEMBLED)) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        KineticBlockEntity.switchToBlockState(level, pos, state.setValue(FACING, state.getValue(FACING).getOpposite()));
        IWrenchable.playRotateSound(level, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!part.blading() || state.getValue(ASSEMBLED) || !stack.is(SplittheAtom.STEEL_CASING_ITEM.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide()) {
            return ItemInteractionResult.SUCCESS;
        }
        TurbineStructure.Survey result = TurbineStructure.encase(level, pos, stack, player.isCreative());
        if (result.layout() == null) {
            if (result.problem() != null) {
                player.displayClientMessage(result.problem().copy().withStyle(ChatFormatting.RED), true);
            }
            return ItemInteractionResult.FAIL;
        }
        TurbineSize size = result.layout().size();
        player.displayClientMessage(Component.translatable("sta.turbine.encased", size.hpStages(), size.lpStages(),
                size.vaned(), size.stages()).withStyle(size.vaned() < size.stages() ? ChatFormatting.GOLD
                        : ChatFormatting.GREEN), true);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!part.blading() || state.getValue(ASSEMBLED)) {
            return Shapes.block();
        }
        return TurbineShapes.loosePart(part, state.getValue(FACING).getAxis());
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !isMoving && state.getValue(ASSEMBLED)
                && level.getBlockEntity(pos) instanceof TurbineComponent component) {
            BlockPos controller = component.controllerPos();
            component.leaveTurbine();
            TurbineStructure.breakUp(level, controller);
        }
        IBE.onRemove(state, level, pos, newState);
    }
}
