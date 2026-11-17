package net.multyfora.sta.cable;

import java.util.List;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.compat.simulated.SteelCableLinks;
import net.multyfora.sta.generator.GeneratorBlockEntity;
import net.multyfora.sta.StaGoggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.createmod.catnip.math.VecHelper;

import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;

public class CableConnectorBlockEntity extends CableEndpointBlockEntity {

    private final IEnergyStorage machineSide = new MachineSide();
    private BlockCapabilityCache<IEnergyStorage, Direction> machine;
    private Direction machineFacing;
    private ScrollOptionBehaviour<ConnectorMode> mode;

    public CableConnectorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, SplittheAtom.CABLE_CONNECTOR_ENTITY.get(),
                (be, side) -> side == null || side == be.facing() ? be.machineSide : null);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        mode = new ScrollOptionBehaviour<>(ConnectorMode.class, Component.translatable("sta.cable.mode"), this,
                new ModeBox());
        behaviours.add(mode);
        if (SteelCables.LOADED) {
            SteelCableLinks.addHolder(this, behaviours);
        }
    }

    public ConnectorMode mode() {
        return mode.get();
    }

    public void setMode(ConnectorMode wanted) {
        mode.setValue(wanted.ordinal());
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide()) {
            if (SteelCables.LOADED) {
                invalidateRenderBoundingBox();
            }
            return;
        }
        if (SteelCables.LOADED) {
            SteelCableLinks.zap(this);
        }
        if (busy) {
            return;
        }
        ConnectorMode current = mode();
        if (current == ConnectorMode.PULL) {
            pull();
        } else if (current == ConnectorMode.AUTO) {
            equalise();
        }
    }

    private void pull() {
        IEnergyStorage source = machine();
        if (source == null || source == machineSide || !source.canExtract()) {
            return;
        }
        int offered = source.extractEnergy(CableTuning.PULL_PER_TICK, true);
        if (offered <= 0) {
            return;
        }
        busy = true;
        try {
            Direction back = facing().getOpposite();
            int wanted = sendOut(back, offered, true, 0);
            if (wanted <= 0) {
                return;
            }
            int drawn = source.extractEnergy(wanted, false);
            int sent = sendOut(back, drawn, false, 0);
            noteFlow(sent);
            if (sent < drawn) {
                source.receiveEnergy(drawn - sent, false);
            }
        } finally {
            busy = false;
        }
    }

    @Override
    public CableNet.End farEnd(Direction face) {
        if (SteelCables.LOADED && face == facing().getOpposite()) {
            CableConnectorBlockEntity other = SteelCableLinks.partner(this);
            if (other != null) {
                return new CableNet.End(other.getBlockPos(), other.facing().getOpposite(), true, 0);
            }
        }
        return super.farEnd(face);
    }

    @Override
    protected AABB createRenderBoundingBox() {
        AABB rope = SteelCables.LOADED ? SteelCableLinks.renderBounds(this) : null;
        return rope != null ? rope : super.createRenderBoundingBox();
    }

    private boolean balances() {
        return !(level.getBlockEntity(worldPosition.relative(facing())) instanceof GeneratorBlockEntity);
    }

    private void equalise() {
        CableNet.End end = farEnd(facing().getOpposite());
        if (!(CableNet.endpoint(level, end) instanceof CableConnectorBlockEntity other) || other == this
                || other.mode() != ConnectorMode.AUTO || !balances() || !other.balances()) {
            return;
        }
        IEnergyStorage mine = machine();
        IEnergyStorage theirs = other.machine();
        if (mine == null || theirs == null || mine == machineSide || theirs == other.machineSide
                || !mine.canExtract() || !theirs.canReceive()) {
            return;
        }
        long have = mine.getEnergyStored();
        long room = mine.getMaxEnergyStored();
        long held = theirs.getEnergyStored();
        long size = theirs.getMaxEnergyStored();
        if (room <= 0 || size <= 0 || have * size <= held * room) {
            return;
        }
        int share = (int) Math.min(CableTuning.PULL_PER_TICK, (have * size - held * room) / (room + size));
        if (share <= 0) {
            return;
        }
        int taken = theirs.receiveEnergy(mine.extractEnergy(share, true), true);
        if (taken <= 0) {
            return;
        }
        int moved = theirs.receiveEnergy(mine.extractEnergy(taken, false), false);
        noteFlow(moved);
        other.noteFlow(moved);
    }

    public Direction facing() {
        return getBlockState().getValue(CableConnectorBlock.FACING);
    }

    private IEnergyStorage machine() {
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        Direction facing = facing();
        if (machine == null || machineFacing != facing) {
            machineFacing = facing;
            machine = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, server,
                    worldPosition.relative(facing), facing.getOpposite());
        }
        return machine.getCapability();
    }

    private int fromMachine(int amount, boolean simulate) {
        if (level == null || level.isClientSide() || amount <= 0 || busy || mode() == ConnectorMode.PUSH) {
            return 0;
        }
        busy = true;
        try {
            int sent = sendOut(facing().getOpposite(), amount, simulate, 0);
            if (!simulate) {
                noteFlow(sent);
            }
            return sent;
        } finally {
            busy = false;
        }
    }

    @Override
    public int receiveFromCable(Direction face, int amount, boolean simulate, int depth) {
        if (busy || amount <= 0 || mode() == ConnectorMode.PULL) {
            return 0;
        }
        IEnergyStorage target = machine();
        if (target == null || target == machineSide || !target.canReceive()) {
            return 0;
        }
        busy = true;
        try {
            int taken = target.receiveEnergy(amount, simulate);
            if (!simulate) {
                noteFlow(taken);
            }
            return taken;
        } finally {
            busy = false;
        }
    }

    @Override
    public boolean energises(Direction face, int depth) {
        if (recentFlow()) {
            return true;
        }
        IEnergyStorage source = machine();
        return source != null && source != machineSide && source.canExtract() && source.getEnergyStored() > 0;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        StaGoggles.header(tooltip, "cable_connector");
        StaGoggles.stat(tooltip, "cable_mode", Component.translatable(mode().getTranslationKey())
                .withStyle(ChatFormatting.GOLD));
        carrying(tooltip);
        return true;
    }

    private static final class ModeBox extends ValueBoxTransform.Sided {

        @Override
        protected Vec3 getSouthLocation() {
            return VecHelper.voxelSpace(8, 8, 12.25D);
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            Direction facing = state.getValue(CableConnectorBlock.FACING);
            return super.getLocalOffset(level, pos, state)
                    .add(Vec3.atLowerCornerOf(facing.getNormal()).scale(2.5D / 16.0D));
        }

        @Override
        protected boolean isSideActive(BlockState state, Direction direction) {
            return direction.getAxis() != state.getValue(CableConnectorBlock.FACING).getAxis();
        }

        @Override
        public float getScale() {
            return 0.4F;
        }
    }

    private final class MachineSide implements IEnergyStorage {

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            return fromMachine(toReceive, simulate);
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
