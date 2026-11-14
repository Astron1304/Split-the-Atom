package net.multyfora.sta.reactor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class HeatPipeNetwork {

    public static final int MAX_PIPES = 512;

    public record Network(List<BlockPos> vats, List<BlockPos> vessels) {

        public static final Network EMPTY = new Network(List.of(), List.of());
    }

    public enum LoopStatus {
        NONE, FLOWING, FILLING, NO_RETURN, NO_HOT_LEG, BYPASSED, NO_PUMP, PUMP_REVERSED;

        public static LoopStatus byOrdinal(int ordinal) {
            LoopStatus[] values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : NONE;
        }
    }

    public record Loop(BlockPos generator, LoopStatus status, double flow) {
    }

    public record PrimaryLoop(List<Loop> generators, int volume) {

        public static final PrimaryLoop EMPTY = new PrimaryLoop(List.of(), 0);
    }

    private record Leg(Set<BlockPos> pipes, int pumps, boolean output, boolean input, Set<BlockPos> vessels,
            double flow, boolean reversed) {
    }

    private HeatPipeNetwork() {
    }

    public static PrimaryLoop primaryLoop(Level level, SteelVatStructure.Shape shape, BlockPos vat) {
        Set<BlockPos> seen = new HashSet<>();
        List<Leg> legs = new ArrayList<>();
        for (SteelVatStructure.Port port : new SteelVatStructure.Port[] { SteelVatStructure.Port.OUTPUT,
                SteelVatStructure.Port.INPUT }) {
            for (BlockPos nozzle : shape.ports(port)) {
                for (Direction direction : Direction.values()) {
                    BlockPos pipe = nozzle.relative(direction);
                    if (!seen.contains(pipe) && isHeatPipe(level, pipe)) {
                        legs.add(leg(level, pipe, seen, vat, port == SteelVatStructure.Port.OUTPUT));
                    }
                }
            }
        }
        if (legs.isEmpty()) {
            return PrimaryLoop.EMPTY;
        }

        Map<BlockPos, boolean[]> plumbing = new LinkedHashMap<>();
        for (Leg leg : legs) {
            int kind = leg.output() && leg.input() ? 2 : leg.output() ? 0 : 1;
            for (BlockPos vessel : leg.vessels()) {
                plumbing.computeIfAbsent(vessel, key -> new boolean[3])[kind] = true;
            }
        }

        List<Loop> generators = new ArrayList<>();
        Set<Leg> used = new HashSet<>();
        int volume = 0;
        for (Map.Entry<BlockPos, boolean[]> entry : plumbing.entrySet()) {
            boolean[] legsOf = entry.getValue();
            LoopStatus status;
            double flow = 0.0D;
            if (legsOf[0] && legsOf[1]) {
                volume += bundleVolume(level, entry.getKey());
                boolean reversed = false;
                for (Leg leg : legs) {
                    if (leg.output() != leg.input() && leg.vessels().contains(entry.getKey())) {
                        used.add(leg);
                        flow = Math.max(flow, leg.flow());
                        reversed |= leg.reversed();
                    }
                }
                status = reversed ? LoopStatus.PUMP_REVERSED
                        : flow > 0.0D ? LoopStatus.FLOWING : LoopStatus.NO_PUMP;
                if (reversed) {
                    flow = 0.0D;
                }
            } else if (legsOf[2]) {
                status = LoopStatus.BYPASSED;
            } else if (legsOf[0]) {
                status = LoopStatus.NO_RETURN;
            } else {
                status = LoopStatus.NO_HOT_LEG;
            }
            generators.add(new Loop(entry.getKey(), status, flow));
        }
        for (Leg leg : used) {
            volume += (leg.pipes().size() + leg.pumps()) * ReactorTuning.PIPE_HOLDS;
        }
        return new PrimaryLoop(List.copyOf(generators), volume);
    }

    private static int bundleVolume(Level level, BlockPos vessel) {
        if (level.getBlockEntity(vessel) instanceof ReinforcedTankBlockEntity tank) {
            return tank.getWidth() * tank.getWidth() * tank.getHeight() * ReactorTuning.BUNDLE_HOLDS;
        }
        return 0;
    }

    private static Leg leg(Level level, BlockPos start, Set<BlockPos> seen, BlockPos vat, boolean hot) {
        Set<BlockPos> pipes = new LinkedHashSet<>();
        Set<BlockPos> vessels = new LinkedHashSet<>();
        boolean output = false;
        boolean input = false;
        int pumps = 0;
        double flow = 0.0D;
        boolean reversed = false;
        Deque<BlockPos> frontier = new ArrayDeque<>();
        seen.add(start.immutable());
        frontier.add(start.immutable());
        while (!frontier.isEmpty() && pipes.size() < MAX_PIPES) {
            BlockPos pipe = frontier.poll();
            pipes.add(pipe);
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = pipe.relative(direction);
                if (!level.isLoaded(neighbour)) {
                    continue;
                }
                if (isHeatPipe(level, neighbour)) {
                    if (seen.add(neighbour.immutable())) {
                        frontier.add(neighbour.immutable());
                    }
                    continue;
                }
                BlockState state = level.getBlockState(neighbour);
                if (isPump(state) && state.getValue(BlockStateProperties.FACING).getAxis() == direction.getAxis()) {
                    if (!seen.add(neighbour.immutable())) {
                        continue;
                    }
                    pumps++;
                    BlockPos beyond = neighbour.relative(direction);
                    if (isHeatPipe(level, beyond) && seen.add(beyond.immutable())) {
                        frontier.add(beyond.immutable());
                    }
                    float speed = level.getBlockEntity(neighbour) instanceof KineticBlockEntity kinetic
                            ? Math.abs(kinetic.getSpeed()) : 0.0F;
                    if (speed <= 0.0F) {
                        continue;
                    }
                    Direction pushes = state.getValue(BlockStateProperties.FACING);
                    if (pushes == (hot ? direction : direction.getOpposite())) {
                        flow = Math.max(flow, speed * ReactorTuning.COOLANT_FLOW_PER_RPM);
                    } else {
                        reversed = true;
                    }
                    continue;
                }
                BlockEntity entity = level.getBlockEntity(neighbour);
                if (entity instanceof ReinforcedTankBlockEntity tank) {
                    vessels.add(tank.vessel().getBlockPos().immutable());
                } else if (entity instanceof SteelVatBlockEntity part && part.getControllerBE() != null
                        && part.getControllerBE().getBlockPos().equals(vat)) {
                    output |= part.getPort() == SteelVatStructure.Port.OUTPUT;
                    input |= part.getPort() == SteelVatStructure.Port.INPUT;
                }
            }
        }
        return new Leg(pipes, pumps, output, input, vessels, flow, reversed);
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

    public static boolean isPump(BlockState state) {
        return state.getBlock() instanceof IndustrialPumpBlock || state.getBlock() instanceof PumpBlock;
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
