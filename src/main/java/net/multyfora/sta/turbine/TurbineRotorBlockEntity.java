package net.multyfora.sta.turbine;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaNbt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class TurbineRotorBlockEntity extends KineticBlockEntity implements TurbineComponent {

    private static final String KEY_CONTROLLER = "Controller";

    @Nullable
    private BlockPos controller;

    public TurbineRotorBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.TURBINE_ROTOR_ENTITY.get(), pos, state);
    }

    public TurbineRotorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public TurbinePart part() {
        return getBlockState().getBlock() instanceof TurbinePartBlock block ? block.part() : TurbinePart.HP_ROTOR;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level == null || level.isClientSide() || !getBlockState().getValue(TurbinePartBlock.ASSEMBLED)) {
            return;
        }
        if (controller == null || level.isLoaded(controller)
                && !(level.getBlockEntity(controller) instanceof TurbineSteamChestBlockEntity chest
                        && chest.isAssembled())) {
            controller = null;
            level.setBlock(worldPosition, getBlockState().setValue(TurbinePartBlock.ASSEMBLED, false), Block.UPDATE_ALL);
        }
    }

    @Override
    public void joinTurbine(BlockPos controller) {
        this.controller = controller;
        setChanged();
    }

    @Override
    public void leaveTurbine() {
        controller = null;
        setChanged();
    }

    @Override
    @Nullable
    public BlockPos controllerPos() {
        return controller;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean added = controller != null && level != null
                && level.getBlockEntity(controller) instanceof TurbineSteamChestBlockEntity chest
                && chest.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return super.addToGoggleTooltip(tooltip, isPlayerSneaking) || added;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (controller != null) {
            StaNbt.putRelative(tag, KEY_CONTROLLER, worldPosition, controller);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        controller = StaNbt.getRelative(tag, KEY_CONTROLLER, worldPosition);
    }
}
