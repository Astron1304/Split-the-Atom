package net.multyfora.sta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.reactor.ReactorTuning;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.SmallTurbineBlock;
import net.multyfora.sta.turbine.SmallTurbineBlockEntity;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class ReactorPlantDemo {

    public static final int STACK = 3;
    private static final int[][] STACKS = { { 6, -1 }, { 6, 1 }, { 8, -1 }, { 8, 1 } };
    private static final int GENERATOR_HEIGHT = 5;
    private static final int FIRST_TURBINE = GENERATOR_HEIGHT + 2;
    public static final int STEAM_PUMP_RPM = 240;
    public static final int FEED_PUMP_RPM = 256;
    public static final int GENERATOR_WATER = 150000;
    private static final int SETTLE_TICKS = 5;

    private record Feed(int x, int z, Direction out) {
    }

    private static final Feed[] FEEDS = {
            new Feed(9, 0, Direction.EAST),
            new Feed(7, -2, Direction.NORTH),
            new Feed(7, 2, Direction.SOUTH),
    };

    private record Pending(ServerLevel level, BlockPos origin, int delay) {
    }

    private record Report(ServerLevel level, UUID player, BlockPos origin, int delay) {
    }

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final List<Report> REPORTS = new ArrayList<>();

    private ReactorPlantDemo() {
    }

    public static void build(ServerLevel level, ServerPlayer player) {
        BlockPos origin = player.blockPosition().relative(player.getDirection(), 14);
        buildAt(level, origin);
        REPORTS.add(new Report(level, player.getUUID(), origin, 900));
        REPORTS.add(new Report(level, player.getUUID(), origin, 2400));
        player.sendSystemMessage(Component.translatable("commands.sta.reactorplant.built")
                .withStyle(ChatFormatting.GOLD));
    }

    public static void buildAt(ServerLevel level, BlockPos origin) {
        Builder b = new Builder(level, origin);
        b.clear(-2, 0, -5, 12, FIRST_TURBINE + 2 * STACK, 5);

        BlockState casing = SplittheAtom.STEEL_VAT.get().defaultBlockState();
        BlockState glass = SplittheAtom.REACTOR_GLASS_CASING.get().defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (!SteelVatStructure.inFootprint(dx, dz, 1)) {
                    continue;
                }
                b.set(dx, 0, dz, casing);
                b.set(dx, 4, dz, glass);
                for (int y = 1; y <= 3; y++) {
                    if (SteelVatStructure.isWall(dx, dz, 1)) {
                        b.set(dx, y, dz, casing);
                    } else {
                        b.set(dx, y, dz, SplittheAtom.FUEL_ROD.get().defaultBlockState());
                    }
                }
            }
        }

        BlockState heatPipe = SplittheAtom.REACTOR_HEAT_PIPE.get().defaultBlockState();
        for (int x = 3; x <= 5; x++) {
            b.set(x, 1, 0, heatPipe);
        }
        b.set(4, 0, 0, SplittheAtom.PRESSURISER.get().defaultBlockState());

        BlockState tank = SplittheAtom.REINFORCED_TANK.get().defaultBlockState();
        for (int y = 0; y < GENERATOR_HEIGHT; y++) {
            for (int x = 6; x <= 8; x++) {
                for (int z = -1; z <= 1; z++) {
                    b.set(x, y, z, tank);
                }
            }
        }

        BlockState turbine = SplittheAtom.SMALL_TURBINE.get().defaultBlockState()
                .setValue(SmallTurbineBlock.AXIS, Direction.Axis.Y)
                .setValue(SmallTurbineBlock.STAGES, SmallTurbineBlock.MAX_STAGES);
        for (int[] stack : STACKS) {
            b.set(stack[0], GENERATOR_HEIGHT, stack[1], SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                    .setValue(IndustrialPumpBlock.FACING, Direction.UP));
            b.pipe(stack[0], GENERATOR_HEIGHT + 1, stack[1]);
            for (int i = 0; i < STACK; i++) {
                b.set(stack[0], FIRST_TURBINE + 2 * i, stack[1], turbine);
                if (level.getBlockEntity(origin.offset(stack[0], FIRST_TURBINE + 2 * i, stack[1]))
                        instanceof SmallTurbineBlockEntity placed) {
                    placed.staggerScan();
                }
            }
        }
        for (int z : new int[] { -1, 1 }) {
            b.set(7, GENERATOR_HEIGHT, z, cog(Direction.Axis.Y));
        }

        for (Feed feed : FEEDS) {
            buildFeed(b, feed);
        }

        b.refreshPipes();
        PENDING.removeIf(pending -> pending.level() == level && pending.origin().equals(origin));
        PENDING.add(new Pending(level, origin, SETTLE_TICKS));
    }

    private static void buildFeed(Builder b, Feed feed) {
        Direction out = feed.out();
        Direction across = out.getClockWise();
        b.set(feed.x(), 1, feed.z(), SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, out.getOpposite()));
        b.set(feed.x(), 2, feed.z(), cog(out.getAxis()));

        BlockState stone = Blocks.STONE.defaultBlockState();
        for (int depth = 0; depth <= 3; depth++) {
            for (int side = -2; side <= 2; side++) {
                int x = feed.x() + out.getStepX() * depth + across.getStepX() * side;
                int z = feed.z() + out.getStepZ() * depth + across.getStepZ() * side;
                boolean pool = depth >= 1 && depth <= 2 && Math.abs(side) <= 1;
                if (depth > 0 || side != 0) {
                    b.set(x, 0, z, stone);
                }
                if (pool) {
                    b.set(x, 1, z, Blocks.WATER.defaultBlockState());
                } else if (depth > 0 || Math.abs(side) == 1) {
                    b.set(x, 1, z, stone);
                }
            }
        }
    }

    private static BlockState cog(Direction.Axis axis) {
        return AllBlocks.COGWHEEL.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, axis);
    }

    public static void tick(ServerLevel level) {
        for (int i = PENDING.size() - 1; i >= 0; i--) {
            Pending pending = PENDING.get(i);
            if (pending.level() != level) {
                continue;
            }
            if (pending.delay() > 0) {
                PENDING.set(i, new Pending(level, pending.origin(), pending.delay() - 1));
                continue;
            }
            PENDING.remove(i);
            fill(level, pending.origin());
        }

        for (int i = REPORTS.size() - 1; i >= 0; i--) {
            Report report = REPORTS.get(i);
            if (report.level() != level) {
                continue;
            }
            if (report.delay() > 0) {
                REPORTS.set(i, new Report(level, report.player(), report.origin(), report.delay() - 1));
                continue;
            }
            REPORTS.remove(i);
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(report.player());
            if (player != null) {
                player.sendSystemMessage(Component.literal(describe(level, report.origin()))
                        .withStyle(ChatFormatting.GOLD));
            }
        }
    }

    public static void clear(ServerLevel level) {
        PENDING.removeIf(pending -> pending.level() == level);
        REPORTS.removeIf(report -> report.level() == level);
    }

    private static void fill(ServerLevel level, BlockPos origin) {
        if (level.getBlockEntity(origin) instanceof SteelVatBlockEntity vat && vat.isController()) {
            vat.getTank().fill(new FluidStack(Fluids.WATER, vat.getTank().getCapacity()), FluidAction.EXECUTE);
        }
        ReinforcedTankBlockEntity generator = generator(level, origin);
        if (generator != null) {
            ReinforcedFluidTank contents = generator.vesselInventory();
            if (contents != null) {
                contents.fill(new FluidStack(Fluids.WATER, GENERATOR_WATER), FluidAction.EXECUTE);
            }
        }

        Builder b = new Builder(level, origin);
        for (int z : new int[] { -1, 1 }) {
            b.motor(7, GENERATOR_HEIGHT + 1, z, Direction.DOWN, STEAM_PUMP_RPM);
        }
        for (Feed feed : FEEDS) {
            b.motor(feed.x() + feed.out().getStepX(), 2, feed.z() + feed.out().getStepZ(),
                    feed.out().getOpposite(), FEED_PUMP_RPM);
        }
    }

    public static ReinforcedTankBlockEntity generator(ServerLevel level, BlockPos origin) {
        return level.getBlockEntity(origin.offset(6, 0, -1)) instanceof ReinforcedTankBlockEntity tank
                ? tank.vessel() : null;
    }

    public static List<SmallTurbineBlockEntity> turbines(ServerLevel level, BlockPos origin) {
        List<SmallTurbineBlockEntity> found = new ArrayList<>();
        for (int[] stack : STACKS) {
            for (int i = 0; i < STACK; i++) {
                BlockPos pos = origin.offset(stack[0], FIRST_TURBINE + 2 * i, stack[1]);
                if (level.getBlockEntity(pos) instanceof SmallTurbineBlockEntity t) {
                    found.add(t);
                }
            }
        }
        return found;
    }

    public static double totalStress(ServerLevel level, BlockPos origin) {
        double total = 0.0D;
        for (SmallTurbineBlockEntity turbine : turbines(level, origin)) {
            total += turbine.calculateAddedStressCapacity() * Math.abs(turbine.getGeneratedSpeed());
        }
        return total;
    }

    public static String describe(ServerLevel level, BlockPos origin) {
        List<SmallTurbineBlockEntity> turbines = turbines(level, origin);
        long running = turbines.stream().filter(t -> t.getGeneratedSpeed() != 0.0F && !t.isTripped()).count();
        double steam = turbines.stream().mapToDouble(SmallTurbineBlockEntity::getSteamRate).sum();
        String core = "no core";
        if (level.getBlockEntity(origin) instanceof SteelVatBlockEntity vat && vat.isController()) {
            core = String.format(Locale.ROOT, "core %.0f C at %.1f MPa (%.0f%% power)",
                    vat.getTemperature() - WaterPhysics.ZERO_CELSIUS, vat.getPressure() / 1000.0D,
                    ReactorTuning.reactivity(vat.getTemperature()) * 100.0D);
        }
        String steamSide = "no steam generator";
        ReinforcedTankBlockEntity generator = generator(level, origin);
        if (generator != null) {
            steamSide = String.format(Locale.ROOT, "generator %.0f C at %.1f MPa",
                    generator.getTemperature() - WaterPhysics.ZERO_CELSIUS, generator.getPressure() / 1000.0D);
        }
        return String.format(Locale.ROOT, "Reactor plant: %,.0f SU from %d/%d turbines on %.0f mB/t of steam; %s; %s",
                totalStress(level, origin), running, turbines.size(), steam, core, steamSide);
    }

    private static final class Builder {

        private final ServerLevel level;
        private final BlockPos origin;
        private final List<BlockPos> pipes = new ArrayList<>();

        Builder(ServerLevel level, BlockPos origin) {
            this.level = level;
            this.origin = origin;
        }

        void clear(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }

        void set(int x, int y, int z, BlockState state) {
            level.setBlockAndUpdate(origin.offset(x, y, z), state);
        }

        void pipe(int x, int y, int z) {
            set(x, y, z, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
            pipes.add(origin.offset(x, y, z));
        }

        void motor(int x, int y, int z, Direction facing, int rpm) {
            set(x, y, z, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, facing));
            if (level.getBlockEntity(origin.offset(x, y, z)) instanceof CreativeMotorBlockEntity motor) {
                motor.generatedSpeed.setValue(rpm);
            }
        }

        void refreshPipes() {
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
    }
}
