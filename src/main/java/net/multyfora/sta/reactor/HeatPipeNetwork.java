package net.multyfora.sta.reactor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class HeatPipeNetwork {

    public static final int MAX_PIPES = 512;

    public record Network(List<BlockPos> vats, List<BlockPos> vessels) {

        public static final Network EMPTY = new Network(List.of(), List.of());
    }

    private HeatPipeNetwork() {
    }

    public static Network fromVat(Level level, SteelVatStructure.Shape shape) {
        List<BlockPos> pipes = new ArrayList<>();
        for (BlockPos port : shape.ports(SteelVatStructure.Port.OUTPUT)) {
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = port.relative(direction);
                if (isHeatPipe(level, neighbour)) {
                    pipes.add(neighbour);
                }
            }
        }
        return trace(level, pipes);
    }

    public static Network trace(Level level, Collection<BlockPos> starts) {
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        for (BlockPos start : starts) {
            if (isHeatPipe(level, start) && visited.add(start.immutable())) {
                frontier.add(start.immutable());
            }
        }
        if (frontier.isEmpty()) {
            return Network.EMPTY;
        }

        List<BlockPos> vats = new ArrayList<>();
        List<BlockPos> vessels = new ArrayList<>();
        int followed = 0;
        while (!frontier.isEmpty() && followed++ < MAX_PIPES) {
            BlockPos pipe = frontier.poll();
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = pipe.relative(direction);
                if (!level.isLoaded(neighbour)) {
                    continue;
                }
                if (isHeatPipe(level, neighbour)) {
                    if (visited.add(neighbour)) {
                        frontier.add(neighbour);
                    }
                    continue;
                }
                BlockEntity entity = level.getBlockEntity(neighbour);
                if (entity instanceof ReinforcedTankBlockEntity tank) {
                    addOnce(vessels, tank.vessel().getBlockPos());
                } else if (entity instanceof SteelVatBlockEntity part
                        && part.getPort() == SteelVatStructure.Port.OUTPUT) {
                    SteelVatBlockEntity vat = part.getControllerBE();
                    if (vat != null) {
                        addOnce(vats, vat.getBlockPos());
                    }
                }
            }
        }
        return new Network(List.copyOf(vats), List.copyOf(vessels));
    }

    public static boolean isHeatPipe(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof ReactorHeatPipeBlock;
    }

    private static void addOnce(List<BlockPos> found, BlockPos pos) {
        if (!found.contains(pos)) {
            found.add(pos.immutable());
        }
    }
}
