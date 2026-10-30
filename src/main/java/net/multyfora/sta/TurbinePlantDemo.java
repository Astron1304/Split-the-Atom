package net.multyfora.sta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;

import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.SmallTurbineBlock;
import net.multyfora.sta.turbine.SmallTurbineBlockEntity;
import net.multyfora.sta.turbine.TurbineCasingCapBlock;
import net.multyfora.sta.turbine.TurbineCasingCapBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class TurbinePlantDemo {

    public record Settings(int columns, int pumpRpm, boolean big, int stages, boolean cascade) {

        public static Settings starter() {
            return new Settings(1, 36, false, 4, false);
        }

        public static Settings endgame() {
            return new Settings(3, 108, true, 1, false);
        }

        public static Settings cascadeRig() {
            return new Settings(3, 108, true, 4, true);
        }

        public String describe() {
            if (cascade) {
                return "small then big cascade, " + columns + " heated columns, pump " + pumpRpm + " rpm";
            }
            return (big ? "big turbine" : "small turbine, " + stages + " stages") + ", " + columns
                    + " heated columns, pump " + pumpRpm + " rpm";
        }
    }

    private record Rig(ServerLevel level, BlockPos pump, BlockPos feed, BlockPos boiler, BlockPos condenser,
            int rpm) {
    }

    private record Report(ServerLevel level, UUID player, List<BlockPos> turbines, BlockPos boiler, int delay,
            @Nullable BlockPos inlet) {
    }

    private record Loop(ServerLevel level, BlockPos boiler, BlockPos condenser) {
    }

    public static final int SEALED_SHAFT_HEIGHT = 8;
    public static final int SEALED_INLET = 2;
    public static final int SEALED_SMALL = 3;
    public static final int SEALED_BIG = 4;
    public static final int SEALED_EXHAUST = 5;

    private static final List<Rig> RIGS = new ArrayList<>();
    private static final List<Report> REPORTS = new ArrayList<>();
    private static final List<Loop> LOOPS = new ArrayList<>();

    private TurbinePlantDemo() {
    }

    public static void build(ServerLevel level, ServerPlayer player, Settings settings) {
        Direction forward = player.getDirection();
        Direction right = forward.getClockWise();
        BlockPos base = player.blockPosition().relative(forward, 6);
        List<BlockPos> turbines = settings.cascade()
                ? buildCascadeAt(level, base, forward, right, settings)
                : List.of(buildAt(level, base, forward, right, settings));
        BlockPos boiler = at(base, right, forward, -1, 1, -1);
        scheduleReport(level, player, turbines, boiler, 300);
        scheduleReport(level, player, turbines, boiler, 700);
        player.sendSystemMessage(Component.translatable("commands.sta.plant.built", settings.describe())
                .withStyle(ChatFormatting.GOLD));
    }

    public static BlockPos buildAt(ServerLevel level, BlockPos base, Direction forward, Direction right,
            Settings settings) {
        int columns = Mth.clamp(settings.columns(), 1, 9);
        int pumpRpm = Mth.clamp(settings.pumpRpm(), 1, 256);
        int stages = Mth.clamp(settings.stages(), 1, 4);
        List<BlockPos> pipes = new ArrayList<>();

        for (int x = -2; x <= 5; x++) {
            for (int z = -2; z <= 8; z++) {
                for (int y = 0; y <= 8; y++) {
                    level.setBlockAndUpdate(at(base, right, forward, x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }

        for (int y = 1; y <= 3; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    level.setBlockAndUpdate(at(base, right, forward, x, y, z),
                            SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
                }
            }
        }

        List<int[]> spots = columnOrder();
        for (int i = 0; i < columns && i < spots.size(); i++) {
            int[] spot = spots.get(i);
            BlockPos pos = at(base, right, forward, spot[0], 0, spot[1]);
            level.setBlockAndUpdate(pos, AllBlocks.BLAZE_BURNER.get().defaultBlockState()
                    .setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.SEETHING));
            if (level.getBlockEntity(pos) instanceof BlazeBurnerBlockEntity burner) {
                burner.isCreative = true;
            }
        }

        BlockPos pumpPos = at(base, right, forward, 0, 4, 0);
        level.setBlockAndUpdate(pumpPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));
        placePipe(level, at(base, right, forward, 0, 5, 0), pipes);

        BlockPos turbinePos = at(base, right, forward, 0, 6, 0);
        BlockState turbineState = settings.big()
                ? SplittheAtom.BIG_TURBINE.get().defaultBlockState()
                : SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                        .setValue(SmallTurbineBlock.STAGES, stages);
        level.setBlockAndUpdate(turbinePos, turbineState);

        for (int y = 6; y <= 8; y++) {
            for (int x = 1; x <= 3; x++) {
                for (int z = -1; z <= 1; z++) {
                    level.setBlockAndUpdate(at(base, right, forward, x, y, z),
                            SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
                }
            }
        }

        BlockPos feedPos = at(base, right, forward, 1, 5, 0);
        level.setBlockAndUpdate(feedPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.DOWN));
        placePipe(level, at(base, right, forward, 1, 4, 0), pipes);

        refreshPipeStates(level, pipes);

        BlockPos boilerCorner = at(base, right, forward, -1, 1, -1);
        if (level.getBlockEntity(boilerCorner) instanceof ReinforcedTankBlockEntity tank) {
            ReinforcedTankBlockEntity vessel = tank.vessel();
            ReinforcedFluidTank inventory = vessel.vesselInventory();
            if (inventory != null) {
                inventory.fill(new FluidStack(Fluids.WATER, 32000), FluidAction.EXECUTE);
            }
            vessel.setPressure(HeatTuning.AMBIENT_PRESSURE);
        }

        RIGS.removeIf(rig -> rig.level() == level && rig.pump().equals(pumpPos));
        RIGS.add(new Rig(level, pumpPos, feedPos, at(base, right, forward, -1, 1, -1),
                at(base, right, forward, 1, 6, -1), pumpRpm));
        return turbinePos;
    }

    public static List<BlockPos> buildCascadeAt(ServerLevel level, BlockPos base, Direction forward,
            Direction right, Settings settings) {
        int columns = Mth.clamp(settings.columns(), 1, 9);
        int pumpRpm = Mth.clamp(settings.pumpRpm(), 1, 256);
        int stages = Mth.clamp(settings.stages(), 1, 4);
        List<BlockPos> pipes = new ArrayList<>();

        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 5; z++) {
                for (int y = 0; y <= 8; y++) {
                    level.setBlockAndUpdate(at(base, right, forward, x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }

        for (int y = 1; y <= 3; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    level.setBlockAndUpdate(at(base, right, forward, x, y, z),
                            SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
                }
            }
        }

        List<int[]> spots = columnOrder();
        for (int i = 0; i < columns && i < spots.size(); i++) {
            int[] spot = spots.get(i);
            BlockPos pos = at(base, right, forward, spot[0], 0, spot[1]);
            level.setBlockAndUpdate(pos, AllBlocks.BLAZE_BURNER.get().defaultBlockState()
                    .setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.SEETHING));
            if (level.getBlockEntity(pos) instanceof BlazeBurnerBlockEntity burner) {
                burner.isCreative = true;
            }
        }

        BlockPos pumpPos = at(base, right, forward, 0, 4, 0);
        level.setBlockAndUpdate(pumpPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.UP));
        placePipe(level, at(base, right, forward, 0, 5, 0), pipes);

        BlockPos smallPos = at(base, right, forward, 0, 6, 0);
        level.setBlockAndUpdate(smallPos, SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.STAGES, stages));
        BlockPos bigPos = at(base, right, forward, 0, 6, 1);
        level.setBlockAndUpdate(bigPos, SplittheAtom.BIG_TURBINE.get().defaultBlockState());

        for (int y = 6; y <= 8; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = 2; z <= 4; z++) {
                    level.setBlockAndUpdate(at(base, right, forward, x, y, z),
                            SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
                }
            }
        }

        BlockPos feedPos = at(base, right, forward, 0, 5, 2);
        level.setBlockAndUpdate(feedPos, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, Direction.DOWN));
        placePipe(level, at(base, right, forward, 0, 4, 2), pipes);
        placePipe(level, at(base, right, forward, 0, 4, 1), pipes);

        refreshPipeStates(level, pipes);

        BlockPos boilerCorner = at(base, right, forward, -1, 1, -1);
        if (level.getBlockEntity(boilerCorner) instanceof ReinforcedTankBlockEntity tank) {
            ReinforcedTankBlockEntity vessel = tank.vessel();
            ReinforcedFluidTank inventory = vessel.vesselInventory();
            if (inventory != null) {
                inventory.fill(new FluidStack(Fluids.WATER, 32000), FluidAction.EXECUTE);
            }
            vessel.setPressure(HeatTuning.AMBIENT_PRESSURE);
        }

        RIGS.removeIf(rig -> rig.level() == level && rig.pump().equals(pumpPos));
        RIGS.add(new Rig(level, pumpPos, feedPos, boilerCorner, at(base, right, forward, -1, 6, 2), pumpRpm));
        return List.of(smallPos, bigPos);
    }

    public static void buildSealed(ServerLevel level, ServerPlayer player, int columns) {
        Direction forward = player.getDirection();
        Direction right = forward.getClockWise();
        BlockPos base = player.blockPosition().relative(forward, 6);
        BlockPos inlet = buildSealedAt(level, base, forward, right, columns);
        List<BlockPos> sections = List.of(at(base, right, forward, 0, SEALED_SHAFT_HEIGHT, SEALED_SMALL),
                at(base, right, forward, 0, SEALED_SHAFT_HEIGHT, SEALED_BIG));
        BlockPos boiler = at(base, right, forward, -1, 1, -1);
        REPORTS.add(new Report(level, player.getUUID(), sections, boiler, 400, inlet));
        REPORTS.add(new Report(level, player.getUUID(), sections, boiler, 1200, inlet));
        player.sendSystemMessage(Component.translatable("commands.sta.plant.built",
                "sealed small then big line, " + columns + " heated columns").withStyle(ChatFormatting.GOLD));
    }

    public static BlockPos buildSealedAt(ServerLevel level, BlockPos base, Direction forward, Direction right,
            int columns) {
        int heated = Mth.clamp(columns, 1, 9);
        int shaft = SEALED_SHAFT_HEIGHT;
        Direction.Axis axis = forward.getAxis();
        List<BlockPos> pipes = new ArrayList<>();

        for (int x = -4; x <= 4; x++) {
            for (int z = -2; z <= 9; z++) {
                for (int y = 0; y <= shaft + 4; y++) {
                    level.setBlockAndUpdate(at(base, right, forward, x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }

        for (int y = 1; y <= 3; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    level.setBlockAndUpdate(at(base, right, forward, x, y, z),
                            SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
                    level.setBlockAndUpdate(at(base, right, forward, x, y, z + SEALED_EXHAUST + 1),
                            SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
                }
            }
        }
        List<int[]> spots = columnOrder();
        for (int i = 0; i < heated && i < spots.size(); i++) {
            int[] spot = spots.get(i);
            BlockPos pos = at(base, right, forward, spot[0], 0, spot[1]);
            level.setBlockAndUpdate(pos, AllBlocks.BLAZE_BURNER.get().defaultBlockState()
                    .setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.SEETHING));
            if (level.getBlockEntity(pos) instanceof BlazeBurnerBlockEntity burner) {
                burner.isCreative = true;
            }
        }

        BlockPos small = at(base, right, forward, 0, shaft, SEALED_SMALL);
        BlockPos big = at(base, right, forward, 0, shaft, SEALED_BIG);
        level.setBlockAndUpdate(small, SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.AXIS, axis).setValue(SmallTurbineBlock.STAGES, 4));
        level.setBlockAndUpdate(big, SplittheAtom.BIG_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.AXIS, axis));
        SmallTurbineBlock.encaseLine(level, small);

        BlockPos inlet = at(base, right, forward, 0, shaft, SEALED_INLET);
        BlockPos exhaust = at(base, right, forward, 0, shaft, SEALED_EXHAUST);
        level.setBlockAndUpdate(inlet, cap(level, small, forward.getOpposite(), TurbineCasingCapBlock.Role.INLET));
        level.setBlockAndUpdate(exhaust, cap(level, big, forward, TurbineCasingCapBlock.Role.EXHAUST));

        for (int y = 4; y <= shaft; y++) {
            placePipe(level, at(base, right, forward, 0, y, 0), pipes);
        }
        placePipe(level, at(base, right, forward, 0, shaft, SEALED_INLET - 1), pipes);
        for (int y = 4; y <= shaft - 1; y++) {
            placePipe(level, at(base, right, forward, 0, y, SEALED_EXHAUST + 1), pipes);
        }
        refreshPipeStates(level, pipes);

        for (int z = SEALED_EXHAUST + 1; z <= SEALED_EXHAUST + 3; z++) {
            level.setBlockAndUpdate(at(base, right, forward, 0, shaft, z),
                    AllBlocks.SHAFT.get().defaultBlockState().setValue(ShaftBlock.AXIS, axis));
        }

        BlockPos boiler = at(base, right, forward, -1, 1, -1);
        if (level.getBlockEntity(boiler) instanceof ReinforcedTankBlockEntity tank) {
            ReinforcedTankBlockEntity vessel = tank.vessel();
            ReinforcedFluidTank inventory = vessel.vesselInventory();
            if (inventory != null) {
                inventory.fill(new FluidStack(Fluids.WATER, 32000), FluidAction.EXECUTE);
            }
            vessel.setPressure(HeatTuning.AMBIENT_PRESSURE);
        }
        BlockPos condenser = at(base, right, forward, -1, 1, SEALED_EXHAUST);
        LOOPS.removeIf(loop -> loop.level() == level && loop.boiler().equals(boiler));
        LOOPS.add(new Loop(level, boiler, condenser));
        return inlet;
    }

    private static BlockState cap(ServerLevel level, BlockPos end, Direction facing, TurbineCasingCapBlock.Role role) {
        return SplittheAtom.TURBINE_CASING_CAP.get().defaultBlockState()
                .setValue(TurbineCasingCapBlock.FACING, facing)
                .setValue(TurbineCasingCapBlock.SIZE, level.getBlockState(end).getValue(SmallTurbineBlock.CASING))
                .setValue(TurbineCasingCapBlock.ROLE, role);
    }

    private static List<int[]> columnOrder() {
        List<int[]> spots = new ArrayList<>();
        spots.add(new int[] {0, 0});
        spots.add(new int[] {-1, 0});
        spots.add(new int[] {1, 0});
        spots.add(new int[] {0, -1});
        spots.add(new int[] {0, 1});
        spots.add(new int[] {-1, -1});
        spots.add(new int[] {-1, 1});
        spots.add(new int[] {1, -1});
        spots.add(new int[] {1, 1});
        return spots;
    }

    public static void tick(ServerLevel level) {
        for (Rig rig : RIGS) {
            if (rig.level() != level) {
                continue;
            }
            setSpeed(level, rig.pump(), rig.rpm());
            setSpeed(level, rig.feed(), 256);
            transferFeedwater(level, rig.boiler(), rig.condenser());
        }
        for (Loop loop : LOOPS) {
            if (loop.level() == level) {
                transferFeedwater(level, loop.boiler(), loop.condenser());
            }
        }

        for (int i = REPORTS.size() - 1; i >= 0; i--) {
            Report report = REPORTS.get(i);
            if (report.level() != level) {
                continue;
            }
            if (report.delay() > 0) {
                REPORTS.set(i, new Report(report.level(), report.player(), report.turbines(), report.boiler(),
                        report.delay() - 1, report.inlet()));
                continue;
            }
            REPORTS.remove(i);
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(report.player());
            if (player != null) {
                sendReport(level, player, report.turbines(), report.boiler());
                if (report.inlet() != null) {
                    sendLineReport(level, player, report.inlet());
                }
            }
        }
    }

    public static void clear(ServerLevel level) {
        RIGS.removeIf(rig -> rig.level() == level);
        REPORTS.removeIf(report -> report.level() == level);
        LOOPS.removeIf(loop -> loop.level() == level);
    }

    private static void sendLineReport(ServerLevel level, ServerPlayer player, BlockPos inlet) {
        if (!(level.getBlockEntity(inlet) instanceof TurbineCasingCapBlockEntity cap)) {
            return;
        }
        player.sendSystemMessage(Component.translatable("commands.sta.plant.report_line",
                number(cap.getRotorRpm()), number(cap.getStress()), number(cap.getPowerKw()),
                number(cap.getFlowRate()), number(cap.getSupplyPressure()), number(cap.getBackPressure()))
                .withStyle(cap.isTripped() ? ChatFormatting.RED : ChatFormatting.GOLD));
    }

    public static void reportNow(ServerLevel level, ServerPlayer player) {
        SmallTurbineBlockEntity turbine = nearestTurbine(level, player.blockPosition());
        if (turbine == null) {
            player.sendSystemMessage(Component.translatable("commands.sta.plant.no_turbine")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        sendReport(level, player, List.of(turbine.getBlockPos()), turbine.getBlockPos().below(5));
    }

    private static SmallTurbineBlockEntity nearestTurbine(ServerLevel level, BlockPos pos) {
        SmallTurbineBlockEntity best = null;
        double bestDistance = 32.0D * 32.0D;
        for (int x = -32; x <= 32; x += 2) {
            for (int y = -16; y <= 16; y += 2) {
                for (int z = -32; z <= 32; z += 2) {
                    BlockPos at = pos.offset(x, y, z);
                    if (!level.isLoaded(at)) {
                        continue;
                    }
                    if (level.getBlockEntity(at) instanceof SmallTurbineBlockEntity turbine) {
                        double distance = at.distSqr(pos);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = turbine;
                        }
                    }
                }
            }
        }
        return best;
    }

    private static void scheduleReport(ServerLevel level, ServerPlayer player, List<BlockPos> turbines,
            BlockPos boiler, int delay) {
        REPORTS.add(new Report(level, player.getUUID(), turbines, boiler, delay, null));
    }

    private static void sendReport(ServerLevel level, ServerPlayer player, List<BlockPos> turbinePositions,
            BlockPos boilerPos) {
        player.sendSystemMessage(Component.translatable("commands.sta.plant.report_header")
                .withStyle(ChatFormatting.GOLD));
        double totalCapacity = 0.0D;
        double totalPower = 0.0D;
        int count = 0;
        boolean tripped = false;
        for (BlockPos turbinePos : turbinePositions) {
            if (!(level.getBlockEntity(turbinePos) instanceof SmallTurbineBlockEntity turbine)) {
                continue;
            }
            count++;
            totalCapacity += turbine.calculateAddedStressCapacity();
            totalPower += turbine.getPowerKw();
            tripped |= turbine.isTripped();
            player.sendSystemMessage(Component.translatable("commands.sta.plant.report_turbine",
                    number(turbine.getGeneratedSpeed()), number(turbine.calculateAddedStressCapacity()),
                    number(turbine.getPowerKw()), number(turbine.getEfficiency() * 100.0D),
                    number(turbine.getSteamRate()), number(turbine.getBypassRate()),
                    number(turbine.getInletPressure()), number(turbine.getInletTemperature()),
                    number(turbine.getExhaustQuality() * 100.0D), number(turbine.getCondenserPressure()))
                    .withStyle(turbine.isTripped() ? ChatFormatting.RED : ChatFormatting.GRAY));
        }
        if (count == 0) {
            player.sendSystemMessage(Component.translatable("commands.sta.plant.no_turbine")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (count > 1) {
            player.sendSystemMessage(Component.translatable("commands.sta.plant.report_total",
                    number(totalCapacity), number(totalPower), count)
                    .withStyle(tripped ? ChatFormatting.RED : ChatFormatting.GOLD));
        }
        if (level.getBlockEntity(boilerPos) instanceof ReinforcedTankBlockEntity tank) {
            ReinforcedTankBlockEntity vessel = tank.vessel();
            ReinforcedFluidTank inventory = vessel.vesselInventory();
            player.sendSystemMessage(Component.translatable("commands.sta.plant.report_boiler",
                    vessel.getHeaterColumns(), number(vessel.getPressure()), number(vessel.getTemperature()),
                    inventory == null ? 0 : inventory.getFluidAmount(),
                    inventory == null ? 0 : inventory.getSteamAmount())
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private static void setSpeed(ServerLevel level, BlockPos pos, int rpm) {
        if (level.getBlockEntity(pos) instanceof KineticBlockEntity kinetic) {
            kinetic.setSpeed(rpm);
        }
    }

    private static void placePipe(ServerLevel level, BlockPos pos, List<BlockPos> pipes) {
        level.setBlockAndUpdate(pos, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        pipes.add(pos.immutable());
    }

    private static void refreshPipeStates(ServerLevel level, List<BlockPos> pipes) {
        for (BlockPos pos : pipes) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof FluidPipeBlock pipe) {
                BlockState updated = pipe.updateBlockState(state, Direction.UP, null, level, pos);
                if (updated != state) {
                    level.setBlockAndUpdate(pos, updated);
                }
            }
        }
    }

    private static void transferFeedwater(ServerLevel level, BlockPos boilerPos, BlockPos condenserPos) {
        if (!(level.getBlockEntity(boilerPos) instanceof ReinforcedTankBlockEntity boiler)
                || !(level.getBlockEntity(condenserPos) instanceof ReinforcedTankBlockEntity condenser)) {
            return;
        }
        ReinforcedFluidTank source = condenser.vessel().vesselInventory();
        ReinforcedFluidTank target = boiler.vessel().vesselInventory();
        if (source == null || target == null) {
            return;
        }
        int amount = Math.min(Math.min(64, target.getSpace()), source.getFluidAmount());
        if (amount <= 0) {
            return;
        }
        FluidStack drained = source.drain(new FluidStack(Fluids.WATER, amount), FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return;
        }
        int taken = target.fill(drained, FluidAction.EXECUTE);
        if (taken < drained.getAmount()) {
            source.fill(drained.copyWithAmount(drained.getAmount() - taken), FluidAction.EXECUTE);
        }
    }

    private static BlockPos at(BlockPos base, Direction right, Direction forward, int x, int y, int z) {
        return base.offset(right.getStepX() * x + forward.getStepX() * z, y,
                right.getStepZ() * x + forward.getStepZ() * z);
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
