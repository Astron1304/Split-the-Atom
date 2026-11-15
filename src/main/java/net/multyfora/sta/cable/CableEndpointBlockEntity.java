package net.multyfora.sta.cable;

import java.util.List;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.StaGoggles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class CableEndpointBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {

    private static final String KEY_RATE = "Rate";

    private final CableNet.End[] routes = new CableNet.End[6];
    private final int[] routeVersions = new int[6];
    private final long[] routeTimes = new long[6];

    private long moved;
    private long lastFlow = Long.MIN_VALUE / 2;
    private float rate;
    private float syncedRate = -1.0F;
    protected boolean busy;

    protected CableEndpointBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public abstract int receiveFromCable(Direction face, int amount, boolean simulate, int depth);

    public abstract boolean energises(Direction face, int depth);

    public CableNet.End farEnd(Direction face) {
        int slot = face.get3DDataValue();
        CableNet.End known = routes[slot];
        long now = level.getGameTime();
        boolean stale = known == null || routeVersions[slot] != CableNet.version()
                || (!known.settled() && now - routeTimes[slot] >= CableTuning.RETRY_TICKS);
        if (stale) {
            known = CableNet.walk(level, worldPosition, face);
            routes[slot] = known;
            routeVersions[slot] = CableNet.version();
            routeTimes[slot] = now;
        }
        return known;
    }

    protected int sendOut(Direction face, int amount, boolean simulate, int depth) {
        if (amount <= 0 || depth > CableTuning.MAX_DEPTH) {
            return 0;
        }
        CableEndpointBlockEntity target = CableNet.endpoint(level, farEnd(face));
        if (target == null || target == this) {
            return 0;
        }
        return target.receiveFromCable(farEnd(face).face(), amount, simulate, depth + 1);
    }

    protected boolean upstreamLive(Direction face, int depth) {
        if (depth > CableTuning.MAX_DEPTH) {
            return false;
        }
        CableNet.End end = farEnd(face);
        CableEndpointBlockEntity source = CableNet.endpoint(level, end);
        return source != null && source != this && source.energises(end.face(), depth + 1);
    }

    protected void noteFlow(int amount) {
        if (amount > 0) {
            moved += amount;
            lastFlow = level.getGameTime();
        }
    }

    public boolean recentFlow() {
        return level != null && level.getGameTime() - lastFlow < CableTuning.LIVE_TICKS;
    }

    public float rate() {
        return rate;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || level.getGameTime() % CableTuning.RATE_WINDOW != 0) {
            return;
        }
        rate = moved / (float) CableTuning.RATE_WINDOW;
        moved = 0;
        if (rate != syncedRate) {
            syncedRate = rate;
            sendData();
        }
    }

    protected void carrying(List<Component> tooltip) {
        StaGoggles.stat(tooltip, "cable_carrying", rate > 0.0F ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY,
                "cable_carrying_of", StaGoggles.whole(rate));
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putFloat(KEY_RATE, rate);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            rate = tag.getFloat(KEY_RATE);
        }
    }
}
