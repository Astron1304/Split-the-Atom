package net.multyfora.sta.cable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.multyfora.sta.StaGoggles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class CableJunctionBlockEntity extends CableEndpointBlockEntity {

    public CableJunctionBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public boolean merger() {
        return getBlockState().getBlock() instanceof CableJunctionBlock block && block.merger();
    }

    public Direction single() {
        return getBlockState().getValue(CableJunctionBlock.FACING);
    }

    public List<Direction> triple() {
        List<Direction> ports = new ArrayList<>(3);
        Direction single = single();
        for (Direction side : Direction.values()) {
            if (side != single && CableJunctionBlock.hasPort(getBlockState(), side)) {
                ports.add(side);
            }
        }
        return ports;
    }

    @Override
    public int receiveFromCable(Direction face, int amount, boolean simulate, int depth) {
        if (busy || amount <= 0 || !CableJunctionBlock.hasPort(getBlockState(), face)) {
            return 0;
        }
        boolean merger = merger();
        if (merger == (face == single())) {
            return 0;
        }
        busy = true;
        try {
            int sent = merger ? sendOut(single(), amount, simulate, depth) : split(amount, simulate, depth);
            if (!simulate) {
                noteFlow(sent);
            }
            return sent;
        } finally {
            busy = false;
        }
    }

    private int split(int amount, boolean simulate, int depth) {
        List<Direction> outputs = triple();
        int[] room = new int[outputs.size()];
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < room.length; i++) {
            room[i] = sendOut(outputs.get(i), amount, true, depth);
            if (room[i] > 0) {
                order.add(i);
            }
        }
        order.sort(Comparator.comparingInt(i -> room[i]));
        int remaining = amount;
        int total = 0;
        for (int k = 0; k < order.size(); k++) {
            int index = order.get(k);
            int share = Math.min(room[index], remaining / (order.size() - k));
            if (share <= 0) {
                continue;
            }
            int sent = simulate ? share : sendOut(outputs.get(index), share, false, depth);
            remaining -= sent;
            total += sent;
        }
        return total;
    }

    @Override
    public boolean energises(Direction face, int depth) {
        boolean merger = merger();
        if (merger != (face == single()) || busy) {
            return false;
        }
        if (recentFlow()) {
            return true;
        }
        busy = true;
        try {
            if (!merger) {
                return upstreamLive(single(), depth);
            }
            for (Direction input : triple()) {
                if (upstreamLive(input, depth)) {
                    return true;
                }
            }
            return false;
        } finally {
            busy = false;
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean merger = merger();
        StaGoggles.header(tooltip, merger ? "cable_merger" : "cable_splitter");
        carrying(tooltip);
        return true;
    }
}
