package net.multyfora.sta.pipe;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.multyfora.sta.condenser.CondenserBlockEntity;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.fluid.StaFluids;
import net.multyfora.sta.heat.SteamSink;
import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.pump.IndustrialPumpBlockEntity;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.valve.FluidValveBlock;
import com.simibubi.create.content.fluids.pump.PumpBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import net.neoforged.neoforge.fluids.FluidStack;

public final class PipePressure {

    private PipePressure() {
    }

    public record Reading(double pressure, double temperature, boolean foundVessel) {

        public static final Reading NONE =
                new Reading(HeatTuning.AMBIENT_PRESSURE, HeatTuning.AMBIENT_TEMPERATURE, false);

        public boolean exceeds(double rating) {
            return pressure > rating;
        }
    }

    private static final double UNSET = -1.0D;

    private enum Flow {
        ANY,
        OUTWARD,
        INWARD
    }

    private static final class Links {

        private final Level level;
        private final boolean valvesClose;
        private final Flow flow;
        private boolean pumpEdge;

        Links(Level level, boolean valvesClose) {
            this(level, valvesClose, Flow.ANY);
        }

        Links(Level level, boolean valvesClose, Flow flow) {
            this.level = level;
            this.valvesClose = valvesClose;
            this.flow = flow;
        }

        boolean opens(BlockPos pos, Direction side) {
            List<Direction> sides = connections(level, pos);
            return sides == null || sides.contains(side);
        }

        boolean joins(BlockPos from, Direction side) {
            BlockPos to = from.relative(side);
            if (valvesClose && (isClosedValve(level.getBlockState(from)) || isClosedValve(level.getBlockState(to)))) {
                return false;
            }
            pumpEdge = false;
            if (flow != Flow.ANY) {
                pumpEdge = isPump(level.getBlockState(from)) || isPump(level.getBlockState(to));
                Direction travel = flow == Flow.OUTWARD ? side : side.getOpposite();
                if (!passes(level, from, travel) || !passes(level, to, travel)) {
                    return false;
                }
            }
            return opens(from, side) && opens(to, side.getOpposite());
        }
    }

    private static final List<Direction> NOT_A_PIPE = new ArrayList<>(0);
    private static final Long2ObjectOpenHashMap<List<Direction>> CONNECTIONS = new Long2ObjectOpenHashMap<>();
    private static WeakReference<Level> connectionsLevel = new WeakReference<>(null);
    private static int connectionsTick = -1;

    @Nullable
    public static List<Direction> connections(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) {
            return findConnections(level, pos);
        }
        int tick = server.getServer().getTickCount();
        if (connectionsLevel.get() != level || connectionsTick != tick) {
            CONNECTIONS.clear();
            connectionsLevel = new WeakReference<>(level);
            connectionsTick = tick;
        }
        long key = pos.asLong();
        List<Direction> sides = CONNECTIONS.get(key);
        if (sides == null) {
            sides = findConnections(level, pos);
            CONNECTIONS.put(key, sides == null ? NOT_A_PIPE : sides);
            return sides;
        }
        return sides == NOT_A_PIPE ? null : sides;
    }

    @Nullable
    private static List<Direction> findConnections(Level level, BlockPos pos) {
        var pipe = FluidPropagator.getPipe(level, pos);
        if (pipe == null) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof FluidPipeBlock fluidPipe) {
            state = fluidPipe.updateBlockState(state, Direction.UP, null, level, pos);
        }
        return FluidPropagator.getPipeConnections(state, pipe);
    }

    public static boolean joins(Level level, BlockPos from, Direction side) {
        return new Links(level, true).joins(from, side);
    }

    public static Reading at(Level level, BlockPos pos) {
        return scan(level, pos, 0);
    }

    public static Reading nearest(Level level, BlockPos origin, int budget) {
        ReinforcedTankBlockEntity tank = nearestVessel(level, origin, budget);
        return tank == null ? Reading.NONE : new Reading(tank.getPressure(), tank.getTemperature(), true);
    }

    public static Reading nearestExhaust(Level level, BlockPos origin, int budget) {
        SteamSink sink = nearestSink(level, origin, budget, true);
        return sink == null ? Reading.NONE : new Reading(sink.getPressure(), sink.getTemperature(), true);
    }

    @Nullable
    public static SteamSink sinkAt(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ReinforcedTankBlockEntity tank) {
            return tank.vessel();
        }
        if (level.getBlockEntity(pos) instanceof CondenserBlockEntity condenser) {
            return condenser.controller();
        }
        return null;
    }

    @Nullable
    public static SteamSink nearestSink(Level level, BlockPos origin, int budget, boolean throughClosedValves) {
        if (!throughClosedValves && isClosedValve(level.getBlockState(origin))) {
            return null;
        }
        Links links = new Links(level, !throughClosedValves, Flow.OUTWARD);
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(origin.immutable());
        visited.add(origin);

        int scanned = 0;
        while (!frontier.isEmpty() && scanned < budget) {
            BlockPos current = frontier.removeFirst();
            scanned++;
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = current.relative(direction);
                if (!level.isLoaded(neighbour) || visited.contains(neighbour) || !links.joins(current, direction)) {
                    continue;
                }
                visited.add(neighbour);
                SteamSink sink = sinkAt(level, neighbour);
                if (sink != null && !(level.getBlockEntity(neighbour) instanceof CondenserBlockEntity condenser
                        && condenser.isWaterboxFace(direction.getOpposite()))) {
                    return sink;
                }
                if (carriesFluid(level, neighbour)
                        && (throughClosedValves || !isClosedValve(level.getBlockState(neighbour)))) {
                    frontier.addLast(neighbour.immutable());
                }
            }
        }
        return null;
    }

    @Nullable
    public static ReinforcedTankBlockEntity nearestVessel(Level level, BlockPos origin, int budget) {
        return nearestVessel(level, origin, budget, true);
    }

    @Nullable
    public static ReinforcedTankBlockEntity nearestVessel(Level level, BlockPos origin, int budget,
            boolean throughClosedValves) {
        if (!throughClosedValves && isClosedValve(level.getBlockState(origin))) {
            return null;
        }
        Links links = new Links(level, !throughClosedValves, Flow.INWARD);
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(origin.immutable());
        visited.add(origin);

        int scanned = 0;
        while (!frontier.isEmpty() && scanned < budget) {
            BlockPos current = frontier.removeFirst();
            scanned++;
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = current.relative(direction);
                if (!level.isLoaded(neighbour) || visited.contains(neighbour) || !links.joins(current, direction)) {
                    continue;
                }
                visited.add(neighbour);
                if (level.getBlockEntity(neighbour) instanceof ReinforcedTankBlockEntity tank) {
                    return tank.vessel();
                }
                if (carriesFluid(level, neighbour)
                        && (throughClosedValves || !isClosedValve(level.getBlockState(neighbour)))) {
                    frontier.addLast(neighbour.immutable());
                }
            }
        }
        return null;
    }

    public static boolean isClosedValve(BlockState state) {
        return state.getBlock() instanceof FluidValveBlock && !state.getValue(FluidValveBlock.ENABLED);
    }

    public static boolean isPump(BlockState state) {
        return PumpBlock.isPump(state) || state.getBlock() instanceof IndustrialPumpBlock;
    }

    public static boolean passes(Level level, BlockPos pos, Direction travel) {
        return pointsAlong(level.getBlockState(pos), travel) && admitsSteam(level, pos);
    }

    public static boolean pointsAlong(BlockState state, Direction travel) {
        return !isPump(state) || state.getValue(BlockStateProperties.FACING) == travel;
    }

    public static boolean admitsSteam(Level level, BlockPos pos) {
        return !(level.getBlockEntity(pos) instanceof IndustrialPumpBlockEntity pump) || pump.getFiltering() == null
                || pump.getFiltering().test(new FluidStack(StaFluids.STEAM.get(), 1));
    }

    public static Reading scan(Level level, BlockPos origin, int budget) {
        return scan(level, origin, budget, null);
    }

    public static Reading scan(Level level, BlockPos origin, int budget, @Nullable List<BlockPos> network) {
        if (budget <= 0) {
            return scanNeighbours(level, origin);
        }

        Links links = new Links(level, true, Flow.INWARD);
        Set<BlockPos> visited = new HashSet<>();
        Set<BlockPos> segment = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(origin.immutable());
        visited.add(origin);
        if (!isPump(level.getBlockState(origin))) {
            segment.add(origin.immutable());
        }

        double pressure = UNSET;
        double temperature = UNSET;
        boolean found = false;
        int scanned = 0;

        while (!frontier.isEmpty() && scanned < budget) {
            BlockPos current = frontier.removeFirst();
            scanned++;
            boolean inSegment = segment.contains(current);
            if (network != null && inSegment) {
                network.add(current);
            }
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = current.relative(direction);
                if (!level.isLoaded(neighbour) || visited.contains(neighbour) || !links.joins(current, direction)) {
                    continue;
                }
                visited.add(neighbour);

                if (level.getBlockEntity(neighbour) instanceof ReinforcedTankBlockEntity tank) {
                    found = true;
                    pressure = Math.max(pressure, tank.getPressure());
                    temperature = Math.max(temperature, tank.getTemperature());
                } else if (carriesFluid(level, neighbour)) {
                    BlockPos next = neighbour.immutable();
                    frontier.addLast(next);
                    if (inSegment && !links.pumpEdge) {
                        segment.add(next);
                    }
                }
            }
        }

        if (network != null && !frontier.isEmpty()) {
            network.clear();
        }
        return settled(pressure, temperature, found);
    }

    private static Reading scanNeighbours(Level level, BlockPos pos) {
        Links links = new Links(level, true);
        double pressure = UNSET;
        double temperature = UNSET;
        boolean found = false;
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.relative(direction);
            if (level.isLoaded(neighbour) && links.opens(pos, direction) && passes(level, pos, direction.getOpposite())
                    && level.getBlockEntity(neighbour) instanceof ReinforcedTankBlockEntity tank) {
                found = true;
                pressure = Math.max(pressure, tank.getPressure());
                temperature = Math.max(temperature, tank.getTemperature());
            }
        }
        return settled(pressure, temperature, found);
    }

    private static Reading settled(double pressure, double temperature, boolean found) {
        return new Reading(pressure < 0.0D ? HeatTuning.AMBIENT_PRESSURE : pressure,
                temperature < 0.0D ? HeatTuning.AMBIENT_TEMPERATURE : temperature,
                found);
    }

    public static List<BlockPos> run(Level level, BlockPos origin, int budget) {
        List<BlockPos> found = new ArrayList<>();
        Links links = new Links(level, true);
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(origin.immutable());
        visited.add(origin);

        while (!frontier.isEmpty() && found.size() < budget) {
            BlockPos current = frontier.removeFirst();
            if (!carriesFluid(level, current)) {
                continue;
            }
            found.add(current.immutable());

            for (Direction direction : Direction.values()) {
                BlockPos neighbour = current.relative(direction);
                if (level.isLoaded(neighbour) && !visited.contains(neighbour)
                        && FluidPropagator.getPipe(level, neighbour) != null && links.joins(current, direction)) {
                    visited.add(neighbour);
                    frontier.addLast(neighbour.immutable());
                }
            }
        }
        return found;
    }

    @Nullable
    public static <T> T findOnRuns(Level level, BlockPos port, Class<T> type, int budget) {
        return findOnRuns(level, port, type, found -> true, budget);
    }

    @Nullable
    public static <T> T findOnRuns(Level level, BlockPos port, Class<T> type, Predicate<T> wanted, int budget) {
        Links links = new Links(level, true);
        for (Direction side : Direction.values()) {
            BlockPos start = port.relative(side);
            if (!carriesFluid(level, start) || !links.joins(port, side)) {
                continue;
            }
            for (BlockPos pipe : run(level, start, budget)) {
                for (Direction direction : Direction.values()) {
                    BlockPos neighbour = pipe.relative(direction);
                    if (!neighbour.equals(port) && level.isLoaded(neighbour) && links.joins(pipe, direction)
                            && type.isInstance(level.getBlockEntity(neighbour))
                            && wanted.test(type.cast(level.getBlockEntity(neighbour)))) {
                        return type.cast(level.getBlockEntity(neighbour));
                    }
                }
            }
        }
        return null;
    }

    public static boolean carriesFluid(Level level, BlockPos pos) {
        return level.isLoaded(pos) && FluidPropagator.getPipe(level, pos) != null;
    }

    public static boolean isPipe(BlockState state) {
        return state.getBlock() instanceof FluidPipeBlock;
    }

    public static List<ReinforcedTankBlockEntity> vesselsInRun(Level level, BlockPos origin, int budget) {
        Links links = new Links(level, true);
        List<ReinforcedTankBlockEntity> found = new ArrayList<>();
        for (BlockPos pipePos : run(level, origin, budget)) {
            if (level.getBlockEntity(pipePos) instanceof ReinforcedTankBlockEntity direct) {
                addOnce(found, direct);
            }
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = pipePos.relative(direction);
                if (level.isLoaded(neighbour) && links.joins(pipePos, direction)
                        && level.getBlockEntity(neighbour) instanceof ReinforcedTankBlockEntity tank) {
                    addOnce(found, tank);
                }
            }
        }
        return found;
    }

    private static void addOnce(List<ReinforcedTankBlockEntity> found, ReinforcedTankBlockEntity tank) {
        ReinforcedTankBlockEntity vessel = tank.vessel();
        if (!found.contains(vessel)) {
            found.add(vessel);
        }
    }

    public static boolean isReinforced(BlockState state) {
        return state.getBlock() instanceof ReinforcedFluidPipeBlock
                || state.getBlock() instanceof EncasedReinforcedPipeBlock;
    }

    public static double ratingFor(BlockState state) {
        return isReinforced(state) ? HeatTuning.TANK_MAX_PRESSURE : HeatTuning.PIPE_MAX_PRESSURE;
    }

    public static int burst(Level level, BlockPos origin, int budget) {
        List<BlockPos> doomed = new ArrayList<>();
        Links links = new Links(level, true, Flow.OUTWARD);
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(origin.immutable());
        visited.add(origin);
        int scanned = 0;

        while (!frontier.isEmpty() && scanned < budget) {
            BlockPos current = frontier.removeFirst();
            scanned++;
            if (!carriesFluid(level, current)) {
                continue;
            }
            BlockState state = level.getBlockState(current);
            if (isPipe(state) && !isReinforced(state)) {
                doomed.add(current.immutable());
            }

            for (Direction direction : Direction.values()) {
                BlockPos neighbour = current.relative(direction);
                if (level.isLoaded(neighbour) && !visited.contains(neighbour)
                        && FluidPropagator.getPipe(level, neighbour) != null && links.joins(current, direction)) {
                    visited.add(neighbour);
                    frontier.addLast(neighbour.immutable());
                }
            }
        }

        for (BlockPos pos : doomed) {
            level.destroyBlock(pos, true);
            level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.8F, 1.4F);
        }
        return doomed.size();
    }

    public static boolean isOverPressure(Level level, BlockPos pos, double pressure) {
        if (pressure <= HeatTuning.PIPE_MAX_PRESSURE) {
            return false;
        }
        return findStockPipe(level, pos) != null;
    }

    public static BlockPos findStockPipe(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.relative(direction);
            if (!level.isLoaded(neighbour)) {
                continue;
            }
            BlockState state = level.getBlockState(neighbour);
            if (isPipe(state) && !isReinforced(state) && joins(level, pos, direction)) {
                return neighbour.immutable();
            }
        }
        return null;
    }
}
