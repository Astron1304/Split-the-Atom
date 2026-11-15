package net.multyfora.sta.accumulator;

import java.util.List;

import javax.annotation.Nullable;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaGoggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;

public class AccumulatorBlockEntity extends SmartBlockEntity
        implements IMultiBlockEntityContainer, IHaveGoggleInformation {

    private static final String KEY_CONTROLLER = "Controller";
    private static final String KEY_LAST_POS = "LastKnownPos";
    private static final String KEY_UNINITIALIZED = "Uninitialized";
    private static final String KEY_WIDTH = "Width";
    private static final String KEY_HEIGHT = "Height";
    private static final String KEY_ENERGY = "Energy";

    @Nullable
    private BlockPos controller;
    @Nullable
    private BlockPos lastKnownPos;
    private boolean updateConnectivity;
    private boolean stateStale;
    private int width = 1;
    private int height = 1;

    private int energy;
    private int syncedEnergy = -1;
    private int syncCooldown;
    private final IEnergyStorage access = new Access();

    public AccumulatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SplittheAtom.ACCUMULATOR_ENTITY.get(),
                (be, side) -> be.access);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public int blocks() {
        return width * width * height;
    }

    public int capacity() {
        return blocks() * AccumulatorTuning.FE_PER_BLOCK;
    }

    public int energy() {
        return energy;
    }

    public void setEnergy(int amount) {
        energy = Mth.clamp(amount, 0, capacity());
        setChanged();
    }

    public int comparatorLevel() {
        AccumulatorBlockEntity head = getControllerBE();
        if (head == null || head.energy <= 0) {
            return 0;
        }
        return 1 + (int) (14L * head.energy / head.capacity());
    }

    public void shareOut() {
        AccumulatorBlockEntity head = getControllerBE();
        if (head == null || level == null || head.blocks() <= 1) {
            return;
        }
        int share = head.energy / head.blocks();
        BlockPos origin = head.getBlockPos();
        for (BlockPos cell : BlockPos.betweenClosed(origin,
                origin.offset(head.width - 1, head.height - 1, head.width - 1))) {
            if (level.getBlockEntity(cell) instanceof AccumulatorBlockEntity part) {
                part.energy = share;
                part.setChanged();
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide()) {
            return;
        }
        if (lastKnownPos == null) {
            lastKnownPos = worldPosition;
        } else if (!lastKnownPos.equals(worldPosition)) {
            lastKnownPos = worldPosition;
            removeController(true);
            return;
        }
        if (updateConnectivity) {
            updateConnectivity();
        }
        if (stateStale) {
            refreshState();
        }
        if (!isController()) {
            return;
        }
        if (--syncCooldown <= 0) {
            syncCooldown = AccumulatorTuning.SYNC_INTERVAL;
            if (energy != syncedEnergy) {
                syncedEnergy = energy;
                refreshCharge();
                sendData();
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    private void refreshCharge() {
        double filled = capacity() <= 0 ? 0.0D : (double) energy / capacity() * height;
        for (int y = 0; y < height; y++) {
            double layer = Mth.clamp(filled - y, 0.0D, 1.0D);
            int charge = layer <= 0.0D ? 0
                    : Mth.clamp((int) Math.ceil(layer * AccumulatorTuning.CHARGE_STEPS - 1.0E-6D), 1,
                            AccumulatorTuning.CHARGE_STEPS);
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    BlockPos cell = worldPosition.offset(x, y, z);
                    BlockState state = level.getBlockState(cell);
                    if (AccumulatorBlock.isAccumulator(state) && state.getValue(AccumulatorBlock.CHARGE) != charge) {
                        level.setBlock(cell, state.setValue(AccumulatorBlock.CHARGE, charge), 2);
                    }
                }
            }
        }
    }

    public void queueConnectivityUpdate() {
        updateConnectivity = true;
    }

    private void updateConnectivity() {
        updateConnectivity = false;
        if (level == null || level.isClientSide() || !isController()) {
            return;
        }
        ConnectivityHandler.formMulti(this);
    }

    private void refreshState() {
        stateStale = false;
        if (level == null || level.isClientSide()) {
            return;
        }
        BlockState state = level.getBlockState(worldPosition);
        if (!AccumulatorBlock.isAccumulator(state)) {
            return;
        }
        AccumulatorBlockEntity head = getControllerBE();
        if (head == null) {
            return;
        }
        BlockPos origin = head.getBlockPos();
        int dy = worldPosition.getY() - origin.getY();
        BlockState wanted = state
                .setValue(AccumulatorBlock.WIDTH, Mth.clamp(head.width, 1, AccumulatorTuning.MAX_WIDTH))
                .setValue(AccumulatorBlock.X,
                        Mth.clamp(worldPosition.getX() - origin.getX(), 0, AccumulatorTuning.MAX_WIDTH - 1))
                .setValue(AccumulatorBlock.Z,
                        Mth.clamp(worldPosition.getZ() - origin.getZ(), 0, AccumulatorTuning.MAX_WIDTH - 1))
                .setValue(AccumulatorBlock.BOTTOM, dy == 0)
                .setValue(AccumulatorBlock.TOP, dy == head.height - 1);
        if (wanted != state) {
            level.setBlock(worldPosition, wanted, 2);
        }
    }

    private void gatherEnergy() {
        long total = energy;
        for (BlockPos cell : BlockPos.betweenClosed(worldPosition,
                worldPosition.offset(width - 1, height - 1, width - 1))) {
            if (level.getBlockEntity(cell) instanceof AccumulatorBlockEntity part && part != this) {
                total += part.energy;
                part.energy = 0;
                part.setChanged();
            }
        }
        energy = (int) Math.min(total, capacity());
        syncedEnergy = -1;
        syncCooldown = 0;
    }

    @Override
    public BlockPos getController() {
        return isController() ? worldPosition : controller;
    }

    @Override
    @SuppressWarnings("unchecked")
    public AccumulatorBlockEntity getControllerBE() {
        if (isController()) {
            return this;
        }
        return level != null && level.isLoaded(controller)
                && level.getBlockEntity(controller) instanceof AccumulatorBlockEntity head ? head : null;
    }

    @Override
    public boolean isController() {
        return controller == null || worldPosition.equals(controller);
    }

    @Override
    public void setController(BlockPos pos) {
        if (level == null || level.isClientSide() && !isVirtual()) {
            return;
        }
        if (pos.equals(controller)) {
            return;
        }
        controller = pos;
        stateStale = true;
        setChanged();
        sendData();
    }

    @Override
    public void removeController(boolean keepContents) {
        if (level == null || level.isClientSide()) {
            return;
        }
        updateConnectivity = true;
        stateStale = true;
        controller = null;
        width = 1;
        height = 1;
        syncedEnergy = -1;
        setChanged();
        sendData();
    }

    @Override
    public BlockPos getLastKnownPos() {
        return lastKnownPos;
    }

    @Override
    public void preventConnectivityUpdate() {
        updateConnectivity = false;
    }

    @Override
    public void notifyMultiUpdated() {
        if (level == null || level.isClientSide()) {
            return;
        }
        stateStale = true;
        if (isController()) {
            gatherEnergy();
            for (BlockPos cell : BlockPos.betweenClosed(worldPosition,
                    worldPosition.offset(width - 1, height - 1, width - 1))) {
                if (level.getBlockEntity(cell) instanceof AccumulatorBlockEntity part) {
                    part.stateStale = true;
                }
            }
        }
        setChanged();
        sendData();
    }

    @Override
    public Axis getMainConnectionAxis() {
        return Axis.Y;
    }

    @Override
    public int getMaxLength(Axis longAxis, int width) {
        return longAxis == Axis.Y ? AccumulatorTuning.MAX_HEIGHT : AccumulatorTuning.MAX_WIDTH;
    }

    @Override
    public int getMaxWidth() {
        return AccumulatorTuning.MAX_WIDTH;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public void setHeight(int height) {
        this.height = height;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public void setWidth(int width) {
        this.width = width;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        AccumulatorBlockEntity head = getControllerBE();
        if (head == null) {
            return false;
        }
        StaGoggles.header(tooltip, "accumulator");
        StaGoggles.stat(tooltip, "accumulator_stored", ChatFormatting.AQUA, "accumulator_stored_of",
                StaGoggles.whole(head.energy), StaGoggles.whole(head.capacity()));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        if (updateConnectivity) {
            tag.putBoolean(KEY_UNINITIALIZED, true);
        }
        if (lastKnownPos != null) {
            tag.put(KEY_LAST_POS, NbtUtils.writeBlockPos(lastKnownPos));
        }
        if (!isController()) {
            tag.put(KEY_CONTROLLER, NbtUtils.writeBlockPos(controller));
        }
        tag.putInt(KEY_WIDTH, width);
        tag.putInt(KEY_HEIGHT, height);
        tag.putInt(KEY_ENERGY, energy);
        super.write(tag, registries, clientPacket);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        updateConnectivity = tag.contains(KEY_UNINITIALIZED);
        lastKnownPos = NbtUtils.readBlockPos(tag, KEY_LAST_POS).orElse(null);
        controller = NbtUtils.readBlockPos(tag, KEY_CONTROLLER).orElse(null);
        width = Math.max(1, tag.getInt(KEY_WIDTH));
        height = Math.max(1, tag.getInt(KEY_HEIGHT));
        energy = tag.getInt(KEY_ENERGY);
        super.read(tag, registries, clientPacket);
    }

    private final class Access implements IEnergyStorage {

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            AccumulatorBlockEntity head = getControllerBE();
            if (head == null || toReceive <= 0 || level == null || level.isClientSide()) {
                return 0;
            }
            int taken = Math.min(toReceive, head.capacity() - head.energy);
            if (!simulate && taken > 0) {
                head.energy += taken;
                head.setChanged();
            }
            return Math.max(0, taken);
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            AccumulatorBlockEntity head = getControllerBE();
            if (head == null || toExtract <= 0 || level == null || level.isClientSide()) {
                return 0;
            }
            int given = Math.min(toExtract, head.energy);
            if (!simulate && given > 0) {
                head.energy -= given;
                head.setChanged();
            }
            return given;
        }

        @Override
        public int getEnergyStored() {
            AccumulatorBlockEntity head = getControllerBE();
            return head == null ? 0 : head.energy;
        }

        @Override
        public int getMaxEnergyStored() {
            AccumulatorBlockEntity head = getControllerBE();
            return head == null ? 0 : head.capacity();
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
