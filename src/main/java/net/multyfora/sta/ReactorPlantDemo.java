package net.multyfora.sta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;

import net.multyfora.sta.condenser.CondenserBlockEntity;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.pressuriser.PressuriserBlock;
import net.multyfora.sta.reactor.ReactorTuning;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;
import net.multyfora.sta.turbine.TurbineCommands;
import net.multyfora.sta.turbine.TurbineGeneratorBlockEntity;
import net.multyfora.sta.turbine.TurbineLayout;
import net.multyfora.sta.turbine.TurbineSize;
import net.multyfora.sta.turbine.TurbineSteamChestBlockEntity;
import net.multyfora.sta.vat.SteelVatBlockEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import net.multyfora.sta.tower.CoolingTowerBlockEntity;
import net.multyfora.sta.tower.CoolingTowerTuning;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
public final class ReactorPlantDemo {

    public static final int VAT_LID = 5;
    public static final int GENERATOR_HEIGHT = 5;
    public static final int GENERATOR_WATER = 60000;
    public static final int PUMP_RPM = 256;
    public static final int PRESSURISER_RPM = 256;
    private static final int SETTLE_TICKS = 5;

    public static final TurbineSize TURBINE = new TurbineSize(2, 2, 4, 4);
    public static final int SHAFT_Y = 10;
    public static final int INLET_X = 11;
    public static final int EXHAUST_X = INLET_X + TURBINE.length() - 1;
    private static final int CONDENSER_MIN_X = 14;
    private static final int CONDENSER_INLET_X = 16;
    private static final int TOWER_X = 22;
    private static final int TOWER_Z = 6;
    private static final int TOWER_SPRAY_Y = 5;
    private static final int TOWER_TOP = 45;

    private record Pending(ServerLevel level, BlockPos origin, int delay, PlantBuilder builder) {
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
        REPORTS.add(new Report(level, player.getUUID(), origin, 4500));
        player.sendSystemMessage(Component.translatable("commands.sta.reactorplant.built")
                .withStyle(ChatFormatting.GOLD));
    }

    public static void buildAt(ServerLevel level, BlockPos origin) {
        PlantBuilder b = new PlantBuilder(level, origin);
        b.clear(-3, 0, -6, 26, 18, 12);
        b.clear(TOWER_X - 2, 19, TOWER_Z - 2, TOWER_X + 2, TOWER_TOP, TOWER_Z + 2);
        b.vat(1, VAT_LID, SplittheAtom.FUEL_ROD.get().defaultBlockState());

        BlockState heatPipe = SplittheAtom.REACTOR_HEAT_PIPE.get().defaultBlockState();
        for (int x = 3; x <= 5; x++) {
            b.set(x, 1, 0, heatPipe);
        }
        BlockState pressuriser = SplittheAtom.PRESSURISER.get().defaultBlockState()
                .setValue(PressuriserBlock.HORIZONTAL_AXIS, Direction.Axis.X);
        b.set(4, 2, 0, pressuriser);
        b.set(4, 3, 0, pressuriser.setValue(PressuriserBlock.HALF, DoubleBlockHalf.UPPER));
        for (int x = 0; x <= 6; x++) {
            b.set(x, 2, 3, heatPipe);
        }
        b.set(6, 2, 2, heatPipe);
        b.pump(3, 2, 3, Direction.WEST, Direction.UP);

        BlockState tank = SplittheAtom.REINFORCED_TANK.get().defaultBlockState();
        for (int y = 0; y < GENERATOR_HEIGHT; y++) {
            for (int x = 6; x <= 8; x++) {
                for (int z = -1; z <= 1; z++) {
                    b.set(x, y, z, tank);
                }
            }
        }

        buildTurbine(b);
        buildCondenser(b);
        buildCoolingTower(b);

        b.pump(16, 1, -3, Direction.NORTH, Direction.EAST);
        for (int x = 7; x <= 16; x++) {
            b.pipe(x, 1, -4);
        }
        b.pipe(7, 1, -3);
        b.pipe(7, 1, -2);

        b.refreshPipes();
        PENDING.removeIf(pending -> pending.level() == level && pending.origin().equals(origin));
        b.motor(2, 3, 3, Direction.EAST, PUMP_RPM);
        b.motor(17, 1, -4, Direction.SOUTH, PUMP_RPM);
        b.motor(20, 3, -1, Direction.WEST, PUMP_RPM);
        b.motor(20, 0, -1, Direction.WEST, PUMP_RPM);
        b.motor(TOWER_X, 1, TOWER_Z + 4, Direction.NORTH, PUMP_RPM);
        b.motor(3, 3, 0, Direction.EAST, PRESSURISER_RPM);
        PENDING.add(new Pending(level, origin, SETTLE_TICKS, b));
    }

    private static void buildTurbine(PlantBuilder b) {
        TurbineSteamChestBlockEntity chest = TurbineCommands.place(b.level, b.at(INLET_X, SHAFT_Y, 0), Direction.EAST,
                TURBINE);
        TurbineLayout layout = chest == null ? null : chest.layout();
        if (layout == null) {
            return;
        }
        for (int x = 1; x <= 2; x++) {
            b.set(EXHAUST_X + x, SHAFT_Y, 0, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        }

        BlockPos inlet = layout.inletPort().subtract(b.origin);
        int above = inlet.getY() + 1;
        for (int y = GENERATOR_HEIGHT; y <= above; y++) {
            b.pipe(7, y, 0);
        }
        for (int x = 8; x <= inlet.getX(); x++) {
            b.pipe(x, above, 0);
        }

        BlockPos exhaust = layout.exhaustPort().subtract(b.origin);
        for (int x = exhaust.getX(); x >= CONDENSER_INLET_X; x--) {
            b.pipe(x, exhaust.getY() - 1, 0);
        }
    }

    private static void buildCondenser(PlantBuilder b) {
        BlockState condenser = SplittheAtom.CONDENSER.get().defaultBlockState();
        for (int x = 0; x < 5; x++) {
            for (int y = 0; y < 5; y++) {
                for (int z = 0; z < 5; z++) {
                    b.set(CONDENSER_MIN_X + x, y, z - 2, condenser);
                }
            }
        }
    }

    private static void buildCoolingTower(PlantBuilder b) {
        BlockState shell = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        for (int x = TOWER_X - 2; x <= TOWER_X + 2; x++) {
            for (int z = TOWER_Z - 2; z <= TOWER_Z + 2; z++) {
                boolean wall = Math.abs(x - TOWER_X) == 2 || Math.abs(z - TOWER_Z) == 2;
                if (!wall) {
                    b.set(x, 0, z, SplittheAtom.COOLING_TOWER_BASIN.get().defaultBlockState());
                    b.set(x, TOWER_SPRAY_Y, z, SplittheAtom.COOLING_TOWER_SPRAY.get().defaultBlockState());
                    continue;
                }
                for (int y = 0; y <= TOWER_TOP; y++) {
                    b.set(x, y, z, shell);
                }
            }
        }

        b.pump(19, 3, 0, Direction.EAST, Direction.NORTH);
        for (int z = 0; z <= 3; z++) {
            b.pipe(20, 3, z);
        }
        b.pipe(20, 4, 3);
        b.pipe(20, 5, 3);
        b.pipe(21, 5, 3);
        b.pipe(22, 5, 3);
        b.pipe(22, 5, 4);

        b.pump(19, 0, 0, Direction.WEST, Direction.NORTH);
        for (int z = 0; z <= 3; z++) {
            b.pipe(20, 0, z);
        }
        b.pipe(21, 0, 3);
        b.pipe(22, 0, 3);
        b.pipe(22, 0, 4);

        BlockState stone = Blocks.STONE.defaultBlockState();
        for (int x = TOWER_X - 2; x <= TOWER_X + 2; x++) {
            for (int z = TOWER_Z + 3; z <= TOWER_Z + 6; z++) {
                b.set(x, -1, z, stone);
                boolean pond = Math.abs(x - TOWER_X) <= 1 && z >= TOWER_Z + 4 && z <= TOWER_Z + 5;
                if (pond) {
                    b.set(x, 0, z, Blocks.WATER.defaultBlockState());
                } else if (!(x == TOWER_X && z == TOWER_Z + 3)) {
                    b.set(x, 0, z, stone);
                }
            }
        }
        b.pump(TOWER_X, 0, TOWER_Z + 3, Direction.NORTH, Direction.UP);
        b.pipe(TOWER_X, 0, TOWER_Z + 2);
    }

    public static void tick(ServerLevel level) {
        for (int i = PENDING.size() - 1; i >= 0; i--) {
            Pending pending = PENDING.get(i);
            if (pending.level() != level) {
                continue;
            }
            if (pending.delay() > 0) {
                PENDING.set(i, new Pending(level, pending.origin(), pending.delay() - 1, pending.builder()));
                continue;
            }
            PENDING.remove(i);
            fill(level, pending.origin());
            pending.builder().startMotors();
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
        for (int x = TOWER_X - 1; x <= TOWER_X + 1; x++) {
            for (int z = TOWER_Z - 1; z <= TOWER_Z + 1; z++) {
                IFluidHandler basin = level.getCapability(Capabilities.FluidHandler.BLOCK, origin.offset(x, 0, z),
                        null);
                if (basin != null) {
                    basin.fill(new FluidStack(Fluids.WATER, CoolingTowerTuning.BASIN_CAPACITY / 2),
                            FluidAction.EXECUTE);
                }
            }
        }
    }

    public static ReinforcedTankBlockEntity generator(ServerLevel level, BlockPos origin) {
        return level.getBlockEntity(origin.offset(6, 0, -1)) instanceof ReinforcedTankBlockEntity tank
                ? tank.vessel() : null;
    }

    public static TurbineSteamChestBlockEntity turbine(ServerLevel level, BlockPos origin) {
        return level.getBlockEntity(origin.offset(INLET_X, SHAFT_Y, 0)) instanceof TurbineSteamChestBlockEntity chest
                ? chest : null;
    }

    public static TurbineGeneratorBlockEntity generatorEnd(ServerLevel level, BlockPos origin) {
        return level.getBlockEntity(origin.offset(EXHAUST_X, SHAFT_Y, 0)) instanceof TurbineGeneratorBlockEntity hood
                ? hood : null;
    }

    public static CondenserBlockEntity condenser(ServerLevel level, BlockPos origin) {
        return level.getBlockEntity(origin.offset(CONDENSER_MIN_X, 0, -2)) instanceof CondenserBlockEntity part
                ? part.controller() : null;
    }

    public static CoolingTowerBlockEntity tower(ServerLevel level, BlockPos origin) {
        return level.getBlockEntity(origin.offset(TOWER_X, TOWER_SPRAY_Y, TOWER_Z - 1))
                instanceof CoolingTowerBlockEntity spray ? spray : null;
    }

    public static double totalStress(ServerLevel level, BlockPos origin) {
        TurbineGeneratorBlockEntity hood = generatorEnd(level, origin);
        return hood == null ? 0.0D : hood.rotor().stressUnits();
    }

    public static String describe(ServerLevel level, BlockPos origin) {
        String core = "no core";
        if (level.getBlockEntity(origin) instanceof SteelVatBlockEntity vat && vat.isController()) {
            core = String.format(Locale.ROOT, "core %.0f C at %.1f MPa (%.0f%% power), %.0f mB/t round the loop, "
                    + "back at %.0f C", celsius(vat.getTemperature()), vat.getPressure() / 1000.0D,
                    ReactorTuning.reactivity(vat.getTemperature()) * 100.0D, vat.getLoopFlow(),
                    celsius(vat.getColdLegTemperature()));
        }
        ReinforcedTankBlockEntity generator = generator(level, origin);
        String steamSide = generator == null ? "no steam generator" : String.format(Locale.ROOT,
                "generator %.0f C at %.1f MPa holding %d mB", celsius(generator.getTemperature()),
                generator.getPressure() / 1000.0D, generator.vesselInventory().getFluidAmount());
        TurbineSteamChestBlockEntity chest = turbine(level, origin);
        TurbineGeneratorBlockEntity hood = generatorEnd(level, origin);
        String turbine = chest == null || hood == null || !chest.isAssembled() ? "no turbine" : String.format(Locale.ROOT,
                "turbine %.0f rpm on %d mB/t at %.1f MPa (crossover %.0f kPa), back pressure %.1f kPa",
                Math.abs(hood.getSpeed()), chest.steam().hpFlow(), chest.steam().inletPressure() / 1000.0D,
                chest.steam().crossoverPressure(), chest.steam().hoodPressure());
        CondenserBlockEntity condenser = condenser(level, origin);
        String condensing = condenser == null ? "no condenser" : String.format(Locale.ROOT,
                "condenser at %.1f kPa, cooling water %.0f mB/t in at %.0f C out at %.0f C", condenser.getPressure(),
                condenser.getCoolantFlow(), celsius(condenser.getCoolantInletTemperature()),
                celsius(condenser.getCoolantOutletTemperature()));
        CoolingTowerBlockEntity tower = tower(level, origin);
        String towers = tower == null ? "no tower" : String.format(Locale.ROOT,
                "tower spraying %.0f mB/t down to %.0f C, %.1f mB/t of it lost as vapour", towerFlow(level, origin),
                celsius(tower.getOutletTemperature()), towerEvaporation(level, origin));
        return String.format(Locale.ROOT, "Reactor plant: %,.0f SU; %s; %s; %s; %s; %s", totalStress(level, origin),
                core, steamSide, turbine, condensing, towers);
    }

    public static double towerFlow(ServerLevel level, BlockPos origin) {
        CoolingTowerBlockEntity tower = tower(level, origin);
        return tower == null ? 0.0D : tower.header().stream().mapToDouble(CoolingTowerBlockEntity::getFlow).sum();
    }

    public static double towerEvaporation(ServerLevel level, BlockPos origin) {
        CoolingTowerBlockEntity tower = tower(level, origin);
        return tower == null ? 0.0D
                : tower.header().stream().mapToDouble(CoolingTowerBlockEntity::getEvaporation).sum();
    }

    private static double celsius(double kelvin) {
        return kelvin - WaterPhysics.ZERO_CELSIUS;
    }
}
