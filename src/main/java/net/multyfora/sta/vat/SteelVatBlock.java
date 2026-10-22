package net.multyfora.sta.vat;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.fluid.FluidHelper;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import net.neoforged.neoforge.fluids.FluidStack;

public class SteelVatBlock extends Block implements IBE<SteelVatBlockEntity>, IWrenchable {

    public static final MapCodec<SteelVatBlock> CODEC = simpleCodec(SteelVatBlock::new);

    public SteelVatBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public Class<SteelVatBlockEntity> getBlockEntityClass() {
        return SteelVatBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SteelVatBlockEntity> getBlockEntityType() {
        return SplittheAtom.STEEL_VAT_ENTITY.get();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        SteelVatStructure.rebuild(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = pos.relative(direction);
                if (SteelVatStructure.isVat(level, neighbour)) {
                    level.scheduleTick(neighbour, level.getBlockState(neighbour).getBlock(), 1);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        SteelVatBlockEntity part = getBlockEntity(level, pos);
        SteelVatBlockEntity vat = part == null ? null : part.getControllerBE();
        if (vat == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        FluidStack before = vat.getTank().getFluid().copy();
        SoundEvent sound = null;
        if (FluidHelper.tryEmptyItemIntoBE(level, player, hand, stack, vat)) {
            sound = FluidHelper.getEmptySound(vat.getTank().getFluid());
        } else if (FluidHelper.tryFillItemFromBE(level, player, hand, stack, vat)) {
            sound = FluidHelper.getFillSound(before);
        } else if (GenericItemEmptying.canItemBeEmptied(level, stack)
                || GenericItemFilling.canItemBeFilled(level, stack)) {
            return ItemInteractionResult.SUCCESS;
        } else {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (sound != null && !level.isClientSide) {
            level.playSound(null, pos, sound, SoundSource.BLOCKS, .5f, 1f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
