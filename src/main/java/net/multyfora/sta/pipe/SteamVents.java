package net.multyfora.sta.pipe;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.multyfora.sta.burns.SteamBurns;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.particle.SteamJetOptions;
import net.multyfora.sta.pump.IndustrialPumpBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class SteamVents {

    public record Mouth(BlockPos pos, Direction face, double driveSpeed, boolean steamSpace) {
    }

    private record Step(BlockPos pos, Direction entry, double drive) {
    }

    private SteamVents() {
    }

    public static void walk(ServerLevel level, BlockPos start, Direction entry, boolean steamSpace, List<Mouth> mouths) {
        Set<BlockPos> visited = new HashSet<>();
        Deque<Step> frontier = new ArrayDeque<>();
        frontier.addLast(new Step(start, entry, 0.0D));
        int scanned = 0;

        while (!frontier.isEmpty() && scanned < HeatTuning.PIPE_SCAN_BUDGET) {
            Step step = frontier.removeFirst();
            if (!visited.add(step.pos())) {
                continue;
            }
            scanned++;
            double drive = Math.max(step.drive(), outwardDriveAlong(level, step.pos(), step.entry()));

            for (Direction side : pipeConnections(level, step.pos())) {
                BlockPos neighbour = step.pos().relative(side);
                if (!level.isLoaded(neighbour)) {
                    continue;
                }
                if (carriesFluid(level, neighbour)) {
                    if (!visited.contains(neighbour)) {
                        frontier.addLast(new Step(neighbour, side, drive));
                    }
                    continue;
                }
                if (!steamSpace && drive < HeatTuning.PUMP_MINIMUM_SPEED) {
                    continue;
                }
                if (FluidPropagator.isOpenEnd(level, step.pos(), side)) {
                    add(mouths, new Mouth(step.pos(), side, drive, steamSpace));
                }
            }
        }
    }

    public static boolean opensToAir(ServerLevel level, BlockPos pos, Direction face) {
        BlockPos outside = pos.relative(face);
        if (!level.isLoaded(outside) || carriesFluid(level, outside)) {
            return false;
        }
        BlockState state = level.getBlockState(outside);
        return state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    public static double pressureFlow(double pressure) {
        return Math.max(0.0D, pressure - HeatTuning.AMBIENT_PRESSURE) / HeatTuning.PIPE_VENT_KPA_PER_MBT;
    }

    public static double flow(Mouth mouth, double pressure) {
        double flow = HeatTuning.TANK_VENT_RATE_MBT_PER_TICK * mouth.driveSpeed() / HeatTuning.PUMP_REFERENCE_SPEED;
        return mouth.steamSpace() ? flow + pressureFlow(pressure) : flow;
    }

    public static double plumeReach(double pressure) {
        return Mth.clamp(1.5D + (pressure - HeatTuning.STEAM_JET_PRESSURE) / 400.0D, 2.0D, 12.0D);
    }

    public static void jet(ServerLevel level, Mouth mouth, double pressure, double temperature) {
        double across = Mth.clamp((pressure - HeatTuning.STEAM_JET_PRESSURE)
                / (HeatTuning.TANK_MAX_PRESSURE - HeatTuning.STEAM_JET_PRESSURE), 0.0D, 1.0D);
        jet(level, mouth, pressure, temperature, plumeReach(pressure), across);
    }

    public static void exhaustJet(ServerLevel level, Mouth mouth, double pressure, double temperature, double flow) {
        double across = Mth.clamp(flow / HeatTuning.EXHAUST_PLUME_FULL_FLOW, 0.0D, 1.0D);
        double reach = 2.0D + 8.0D * Math.sqrt(across);
        jet(level, mouth, Math.max(pressure, HeatTuning.STEAM_JET_PRESSURE + 400.0D * across), temperature, reach,
                across);
    }

    private static void jet(ServerLevel level, Mouth mouth, double pressure, double temperature, double reach,
            double across) {
        BlockPos pos = mouth.pos();
        Direction face = mouth.face();
        double x = pos.getX() + 0.5D + face.getStepX() * 0.51D;
        double y = pos.getY() + 0.5D + face.getStepY() * 0.51D;
        double z = pos.getZ() + 0.5D + face.getStepZ() * 0.51D;
        double size = HeatTuning.STEAM_JET_SIZE_MIN
                + (HeatTuning.STEAM_JET_SIZE_MAX - HeatTuning.STEAM_JET_SIZE_MIN) * Math.sqrt(across);
        level.sendParticles(new SteamJetOptions((float) reach, (float) size, face.get3DDataValue(), (float) pressure,
                (float) temperature, (float) mouth.driveSpeed()), x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        SteamBurns.jet(level, x, y, z, face, reach, size, across);
        float pNorm = (float) across;
        float pitch = 1.15F + 0.65F * (float) Math.pow(pNorm, 0.6D) + (level.random.nextFloat() - 0.5F) * 0.14F;
        float vol = (0.38F + 0.62F * (float) Math.sqrt(pNorm)) * (0.75F + 0.25F * (float) size);
        level.playSound(null, x, y, z, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, vol, pitch);
        if (pNorm > 0.35F) {
            level.playSound(null, x, y, z, SoundEvents.BREEZE_IDLE_AIR, SoundSource.BLOCKS,
                    vol * 0.55F * pNorm, 0.55F + 0.35F * pNorm);
        }
    }

    private static void add(List<Mouth> mouths, Mouth mouth) {
        for (int i = 0; i < mouths.size(); i++) {
            Mouth existing = mouths.get(i);
            if (existing.pos().equals(mouth.pos()) && existing.face() == mouth.face()) {
                if (mouth.driveSpeed() > existing.driveSpeed() || mouth.steamSpace() && !existing.steamSpace()) {
                    mouths.set(i, new Mouth(mouth.pos(), mouth.face(), Math.max(mouth.driveSpeed(),
                            existing.driveSpeed()), mouth.steamSpace() || existing.steamSpace()));
                }
                return;
            }
        }
        mouths.add(mouth);
    }

    private static List<Direction> pipeConnections(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        var pipe = FluidPropagator.getPipe(level, pos);
        if (pipe == null) {
            return List.of();
        }
        if (state.getBlock() instanceof FluidPipeBlock fluidPipe) {
            state = fluidPipe.updateBlockState(state, Direction.UP, null, level, pos);
        }
        return FluidPropagator.getPipeConnections(state, pipe);
    }

    private static double outwardDriveAlong(ServerLevel level, BlockPos pos, Direction travel) {
        BlockState state = level.getBlockState(pos);
        boolean driven = PumpBlock.isPump(state) || state.getBlock() instanceof IndustrialPumpBlock;
        if (!driven || state.getValue(BlockStateProperties.FACING) != travel) {
            return 0.0D;
        }
        if (!(level.getBlockEntity(pos) instanceof KineticBlockEntity kinetic)) {
            return 0.0D;
        }
        return Math.abs(kinetic.getSpeed());
    }

    public static boolean carriesFluid(ServerLevel level, BlockPos pos) {
        return FluidPropagator.getPipe(level, pos) != null;
    }
}
