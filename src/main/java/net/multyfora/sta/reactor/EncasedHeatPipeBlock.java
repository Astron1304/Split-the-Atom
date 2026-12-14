package net.multyfora.sta.reactor;

import java.util.function.Supplier;

import com.simibubi.create.content.decoration.encasing.EncasedBlock;
import com.simibubi.create.content.equipment.wrench.IWrenchable;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class EncasedHeatPipeBlock extends Block implements IWrenchable, EncasedBlock {

    private final Supplier<? extends Block> casing;

    public EncasedHeatPipeBlock(Supplier<? extends Block> casing, Properties properties) {
        super(properties);
        this.casing = casing;
        BlockState state = stateDefinition.any();
        for (EnumProperty<ReactorHeatPipeBlock.Side> side : ReactorHeatPipeBlock.SIDES.values()) {
            state = state.setValue(side, ReactorHeatPipeBlock.Side.NONE);
        }
        registerDefaultState(state);
    }

    @Override
    public Block getCasing() {
        return casing.get();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ReactorHeatPipeBlock.SIDES.values().toArray(EnumProperty[]::new));
    }

    @Override
    public void handleEncasing(BlockState state, Level level, BlockPos pos, ItemStack heldItem, Player player,
            InteractionHand hand, BlockHitResult ray) {
        level.setBlockAndUpdate(pos, ReactorHeatPipeBlock.copySides(state, defaultBlockState()));
    }

    private static BlockState bare(BlockState state) {
        return ReactorHeatPipeBlock.copySides(state, SplittheAtom.REACTOR_HEAT_PIPE.get().defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
            BlockPos pos, BlockPos neighbourPos) {
        return state.setValue(ReactorHeatPipeBlock.SIDES.get(direction),
                ReactorHeatPipeBlock.sideFacing(neighbour, direction));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, context.getClickedPos(), Block.getId(state));
        level.setBlock(context.getClickedPos(), bare(state), Block.UPDATE_ALL);
        return InteractionResult.SUCCESS;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
            Player player) {
        return new ItemStack(SplittheAtom.REACTOR_HEAT_PIPE.get());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(ReactorHeatPipeBlock.SIDES.get(rotation.rotate(direction)),
                    state.getValue(ReactorHeatPipeBlock.SIDES.get(direction)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState flipped = state;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            flipped = flipped.setValue(ReactorHeatPipeBlock.SIDES.get(mirror.mirror(direction)),
                    state.getValue(ReactorHeatPipeBlock.SIDES.get(direction)));
        }
        return flipped;
    }
}
