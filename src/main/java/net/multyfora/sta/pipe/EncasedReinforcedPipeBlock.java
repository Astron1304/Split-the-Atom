package net.multyfora.sta.pipe;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.EncasedPipeBlock;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;

import net.multyfora.sta.SplittheAtom;

import net.createmod.catnip.data.Iterate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class EncasedReinforcedPipeBlock extends EncasedPipeBlock {

    public EncasedReinforcedPipeBlock(Properties properties) {
        super(properties, AllBlocks.INDUSTRIAL_IRON_BLOCK::get);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        ReinforcedFluidPipeBlock pipe = SplittheAtom.REINFORCED_FLUID_PIPE.get();
        BlockState bare = transferSixWayProperties(state, pipe.defaultBlockState());

        Direction firstFound = Direction.UP;
        for (Direction direction : Iterate.directions) {
            if (state.getValue(FACING_TO_PROPERTY_MAP.get(direction))) {
                firstFound = direction;
                break;
            }
        }
        swap(level, pos, pipe.updateBlockState(bare, firstFound, null, level, pos));
        return InteractionResult.SUCCESS;
    }

    @Override
    public void handleEncasing(BlockState state, Level level, BlockPos pos, ItemStack heldItem, Player player,
            InteractionHand hand, BlockHitResult ray) {
        swap(level, pos, transferSixWayProperties(state, defaultBlockState()));
    }

    private static void swap(Level level, BlockPos pos, BlockState state) {
        double pressure = Double.NaN;
        double temperature = Double.NaN;
        if (level.getBlockEntity(pos) instanceof ReinforcedFluidPipeBlockEntity before) {
            pressure = before.getPressure();
            temperature = before.getTemperature();
        }
        FluidTransportBehaviour.cacheFlows(level, pos);
        level.setBlockAndUpdate(pos, state);
        FluidTransportBehaviour.loadFlows(level, pos);
        if (!Double.isNaN(pressure) && level.getBlockEntity(pos) instanceof ReinforcedFluidPipeBlockEntity after) {
            after.setPressure(pressure);
            after.setTemperature(temperature);
        }
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
            Player player) {
        return new ItemStack(SplittheAtom.REINFORCED_FLUID_PIPE_ITEM.get());
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, BlockEntity be) {
        return ItemRequirement.of(SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState(), be);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Class<FluidPipeBlockEntity> getBlockEntityClass() {
        return (Class<FluidPipeBlockEntity>) (Class<?>) ReinforcedFluidPipeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FluidPipeBlockEntity> getBlockEntityType() {
        return SplittheAtom.REINFORCED_FLUID_PIPE_ENTITY.get();
    }
}
