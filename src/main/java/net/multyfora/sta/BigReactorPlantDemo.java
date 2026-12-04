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
import net.multyfora.sta.tower.CoolingTowerBlockEntity;
import net.multyfora.sta.tower.CoolingTowerDemo;
import net.multyfora.sta.tower.CoolingTowerTuning;
import net.multyfora.sta.turbine.TurbineCommands;
import net.multyfora.sta.turbine.TurbineGeneratorBlockEntity;
import net.multyfora.sta.turbine.TurbineLayout;
import net.multyfora.sta.turbine.TurbineSize;
import net.multyfora.sta.turbine.TurbineSteamChestBlockEntity;
import net.multyfora.sta.turbine.TurbineTuning;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class BigReactorPlantDemo {

    public static final int RADIUS = SteelVatStructure.MAX_RADIUS;
    public static final int LID = SteelVatStructure.MAX_HEIGHT;
    public static final int TURBINES_PER_GENERATOR = 4;
    private static final int HOT_Y = (LID - 2) / 2;
    private static final int COLD_Y = HOT_Y + 1;
    private static final int COLD_TRUNK_Y = COLD_Y + 1;
    private static final int COLD_TRUNK_Z = 14;
    private static final int LEG_X = RADIUS + 3;
    private static final int GENERATOR_X = 9;
    private static final int GENERATOR_Z = 15;
    private static final int SHAFT_Y = 10;
    private static final int HOOD_X = 15;
    private static final int[] TURBINE_Z = { 4, 12, 20, 28 };
    private static final int TOWER_X = 50;
    private static final int TOWER_HEIGHT = 92;
    private static final int TOWER_REACH = 15;
    private static final int SPRAY_Y = 9;
    private static final int WARM_Y = 3;
    private static final int COAST = HOOD_X + 4;
    private static final int RISER_X = 34;
    private static final int PUMP_SPACING = 14;
    private static final int DISTANCE = 84;
    private static final int SETTLE_TICKS = 5;
    private static final int RPM = 256;
    private static final boolean[] SIDES = { false, true };

    private record Pending(ServerLevel level, BlockPos origin, int delay, PlantBuilder builder) {
    }

    private record Report(ServerLevel level, UUID player, BlockPos origin, int delay) {
    }

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final List<Report> REPORTS = new ArrayList<>();
    private static TurbineSize turbine;

    private BigReactorPlantDemo() {
    }

    public static TurbineSize turbine() {
        if (turbine == null) {
            TurbineSize best = TurbineSize.LARGE;
            for (int hp = 0; hp <= TurbineTuning.MAX_BLADING / 2; hp++) {
                for (int lp = 0; hp + lp <= TurbineTuning.MAX_BLADING / 2; lp++) {
                    TurbineSize size = new TurbineSize(hp, hp, lp, lp);
                    if (hp + lp > 0 && size.ratedKw() > best.ratedKw()) {
                        best = size;
                    }
                }
            }
            turbine = best;
        }
        return turbine;
    }

    public static void build(ServerLevel level, ServerPlayer player) {
        BlockPos origin = player.blockPosition().relative(player.getDirection(), DISTANCE);
        buildAt(level, origin);
        for (int delay : new int[] { 1200, 3600, 6000 }) {
            REPORTS.add(new Report(level, player.getUUID(), origin, delay));
        }
        player.sendSystemMessage(Component.translatable("commands.sta.bigreactorplant.built")
                .withStyle(ChatFormatting.GOLD));
    }

    public static void buildAt(ServerLevel level, BlockPos origin) {
        PlantBuilder b = new PlantBuilder(level, origin);
        b.clear(-47, 0, -34, 47, 24, 34);
        b.clear(-RADIUS - 2, 25, -RADIUS - 2, RADIUS + 2, 3 * LID + 2, RADIUS + 2);
        b.vat(RADIUS, LID, SplittheAtom.FUEL_ROD.get().defaultBlockState());

        BlockState heatPipe = SplittheAtom.REACTOR_HEAT_PIPE.get().defaultBlockState();
        for (boolean west : SIDES) {
            PlantBuilder leg = b.mirrored(west, false);
            leg.set(LEG_X - 1, HOT_Y, 0, heatPipe);
            leg.box(LEG_X, HOT_Y, -GENERATOR_Z - 2, LEG_X, HOT_Y, GENERATOR_Z + 2, heatPipe);
        }
        for (boolean north : SIDES) {
            PlantBuilder leg = b.mirrored(false, north);
            leg.set(0, COLD_Y, RADIUS + 2, heatPipe);
            leg.pump(0, COLD_Y, RADIUS + 3, Direction.NORTH, Direction.UP);
            leg.motor(0, COLD_Y + 1, RADIUS + 2, Direction.SOUTH, RPM);
            leg.box(0, COLD_Y, RADIUS + 4, 0, COLD_Y, COLD_TRUNK_Z, heatPipe);
            leg.box(-GENERATOR_X - 2, COLD_TRUNK_Y, COLD_TRUNK_Z, GENERATOR_X + 2, COLD_TRUNK_Y, COLD_TRUNK_Z,
                    heatPipe);
        }
        BlockState pressuriser = SplittheAtom.PRESSURISER.get().defaultBlockState()
                .setValue(PressuriserBlock.HORIZONTAL_AXIS, Direction.Axis.Z);
        b.set(LEG_X, HOT_Y + 1, 5, pressuriser);
        b.set(LEG_X, HOT_Y + 2, 5, pressuriser.setValue(PressuriserBlock.HALF, DoubleBlockHalf.UPPER));
        b.motor(LEG_X, HOT_Y + 2, 4, Direction.SOUTH, ReactorPlantDemo.PRESSURISER_RPM);

        for (boolean west : SIDES) {
            buildCoolingTower(b.mirrored(west, false));
        }
        for (boolean west : SIDES) {
            for (boolean north : SIDES) {
                buildQuadrant(b.mirrored(west, north));
            }
        }

        b.refreshPipes();
        PENDING.removeIf(pending -> pending.level() == level && pending.origin().equals(origin));
        PENDING.add(new Pending(level, origin, SETTLE_TICKS, b));
    }

    private static int inletY() {
        return SHAFT_Y + new TurbineLayout(BlockPos.ZERO, Direction.WEST, turbine().parts()).radius(0) + 1;
    }

    private static int exhaustY() {
        TurbineLayout layout = new TurbineLayout(BlockPos.ZERO, Direction.WEST, turbine().parts());
        return SHAFT_Y - layout.radius(layout.length() - 1) - 1;
    }

    private static int generatorHeight() {
        return Math.max(COLD_TRUNK_Y + 1, inletY() + 6);
    }

    private static void buildQuadrant(PlantBuilder q) {
        q.box(GENERATOR_X, 0, GENERATOR_Z, GENERATOR_X + 2, generatorHeight() - 1, GENERATOR_Z + 2,
                SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
        for (int unit = 0; unit < TURBINES_PER_GENERATOR; unit++) {
            buildTurbine(q, unit, TURBINE_Z[unit]);
            buildCondenser(q, TURBINE_Z[unit]);
            buildCoolingLines(q, unit);
            buildFeedPump(q, unit);
        }
    }

    private static void buildTurbine(PlantBuilder q, int unit, int z) {
        TurbineSize size = turbine();
        int chestX = HOOD_X + size.length() - 1;
        TurbineCommands.place(q.level, q.at(chestX, SHAFT_Y, z), q.turn(Direction.WEST), size);
        for (int x = HOOD_X - 2; x < HOOD_X; x++) {
            q.set(x, SHAFT_Y, z, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.X));
        }

        int steamX = GENERATOR_X + 3;
        int header = inletY() + 1 + (unit == 0 ? 2 : unit == 3 ? 4 : 0);
        int ends = GENERATOR_Z + (unit == 1 ? 0 : unit == 2 ? 2 : 1);
        q.pipes(chestX, inletY() + 1, z, chestX, header, z);
        q.pipes(steamX, header, z, chestX, header, z);
        q.pipes(steamX, header, z, steamX, header, ends);

        q.pipe(HOOD_X, exhaustY() - 1, z);
    }

    private static void buildCondenser(PlantBuilder q, int z) {
        q.box(HOOD_X - 2, 0, z - 2, HOOD_X + 3, exhaustY() - 2, z + 1,
                SplittheAtom.CONDENSER.get().defaultBlockState());
    }

    private static void buildCoolingTower(PlantBuilder side) {
        CoolingTowerDemo.raise(side.level, side.at(TOWER_X, 0, 0), TOWER_HEIGHT, SPRAY_Y);

        int pond = TOWER_X + TOWER_REACH;
        BlockState stone = Blocks.STONE.defaultBlockState();
        for (int x = pond; x <= pond + 3; x++) {
            for (int z = -2; z <= 2; z++) {
                side.set(x, -1, z, stone);
                boolean water = x >= pond + 1 && x <= pond + 2 && Math.abs(z) <= 1;
                if (water) {
                    side.set(x, 0, z, Blocks.WATER.defaultBlockState());
                } else if (!(x == pond && z == 0)) {
                    side.set(x, 0, z, stone);
                }
            }
        }
        side.pump(pond, 0, 0, Direction.WEST, Direction.UP);
        side.motor(pond + 1, 1, 0, Direction.WEST, RPM);
        for (int x = pond - 1; !isTowerPart(side, x, 0, 0, false) && x > TOWER_X; x--) {
            side.pipe(x, 0, 0);
        }
    }

    private static boolean isTowerPart(PlantBuilder q, int x, int y, int z, boolean spray) {
        BlockState state = q.level.getBlockState(q.at(x, y, z));
        return state.is(spray ? SplittheAtom.COOLING_TOWER_SPRAY.get() : SplittheAtom.COOLING_TOWER_BASIN.get());
    }

    private static void buildCoolingLines(PlantBuilder q, int unit) {
        int lane = TURBINE_Z[unit];
        int turn = COAST + 2 + 2 * unit;
        int row = 2 + 2 * unit;

        List<int[]> warm = approach(lane, turn, row, WARM_Y, RISER_X);
        for (int y = WARM_Y + 1; y <= SPRAY_Y; y++) {
            warm.add(new int[] { RISER_X, y, row });
        }
        for (int x = RISER_X + 1; x < TOWER_X && !isTowerPart(q, x, SPRAY_Y, row, true); x++) {
            warm.add(new int[] { x, SPRAY_Y, row });
        }
        lay(q, warm, true);

        List<int[]> cold = approach(lane, turn, row, 0, turn);
        for (int x = turn + 1; x < TOWER_X && !isTowerPart(q, x, 0, row, false); x++) {
            cold.add(new int[] { x, 0, row });
        }
        lay(q, cold, false);
    }

    private static List<int[]> approach(int lane, int turn, int row, int y, int end) {
        List<int[]> path = new ArrayList<>();
        for (int x = COAST; x <= turn; x++) {
            path.add(new int[] { x, y, lane });
        }
        for (int z = lane - 1; z >= row; z--) {
            path.add(new int[] { turn, y, z });
        }
        for (int x = turn + 1; x <= end; x++) {
            path.add(new int[] { x, y, row });
        }
        return path;
    }

    private static boolean straight(List<int[]> path, int i) {
        if (i <= 0 || i >= path.size() - 1) {
            return false;
        }
        int[] before = path.get(i - 1);
        int[] here = path.get(i);
        int[] after = path.get(i + 1);
        return here[0] < RISER_X && before[1] == here[1] && after[1] == here[1]
                && after[0] - here[0] == here[0] - before[0] && after[2] - here[2] == here[2] - before[2];
    }

    private static void lay(PlantBuilder q, List<int[]> path, boolean towardTower) {
        int last = 0;
        for (int i = 0; i < path.size(); i++) {
            int[] here = path.get(i);
            boolean pump = false;
            if (straight(path, i)) {
                int next = i + 1;
                while (next < path.size() && !straight(path, next)) {
                    next++;
                }
                pump = next - last > PUMP_SPACING;
            }
            if (!pump) {
                q.pipe(here[0], here[1], here[2]);
                continue;
            }
            last = i;
            int[] after = path.get(i + 1);
            int dx = after[0] - here[0];
            int dz = after[2] - here[2];
            Direction along = dx > 0 ? Direction.EAST : dx < 0 ? Direction.WEST
                    : dz > 0 ? Direction.SOUTH : Direction.NORTH;
            q.pump(here[0], here[1], here[2], towardTower ? along : along.getOpposite(), Direction.UP);
            q.motor(here[0] - dx, here[1] + 1, here[2] - dz, along, RPM);
        }
    }

    private static void buildFeedPump(PlantBuilder q, int unit) {
        int side = HOOD_X - 2;
        int z = TURBINE_Z[unit];
        int tank = GENERATOR_X + 2;
        if (unit == 1) {
            q.pump(side, 1, z + 2, Direction.SOUTH, Direction.WEST);
            q.motor(side - 1, 1, z + 1, Direction.SOUTH, RPM);
            q.pipes(side - 1, 1, GENERATOR_Z, side, 1, GENERATOR_Z);
        } else if (unit == 2) {
            q.pump(side, 3, z - 3, Direction.NORTH, Direction.WEST);
            q.motor(side - 1, 3, z - 2, Direction.NORTH, RPM);
            q.pipes(side - 1, 3, GENERATOR_Z + 1, side, 3, GENERATOR_Z + 1);
        } else if (unit == 0) {
            q.pump(side + 1, 0, z + 2, Direction.SOUTH, Direction.EAST);
            q.motor(side + 2, 0, z + 3, Direction.NORTH, RPM);
            q.pipes(side + 1, 0, z + 3, side + 1, 0, z + 4);
            q.pipes(tank, 0, z + 4, side, 0, z + 4);
            q.pipes(tank, 0, z + 5, tank, 0, GENERATOR_Z - 1);
        } else {
            q.pump(side + 1, 0, z - 3, Direction.NORTH, Direction.EAST);
            q.motor(side + 2, 0, z - 4, Direction.SOUTH, RPM);
            q.pipes(side + 1, 0, z - 5, side + 1, 0, z - 4);
            q.pipes(tank, 0, z - 5, side, 0, z - 5);
            q.pipes(tank, 0, GENERATOR_Z + 3, tank, 0, z - 6);
        }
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
            fill(pending.builder());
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

    private static void fill(PlantBuilder b) {
        ServerLevel level = b.level;
        if (level.getBlockEntity(b.origin) instanceof SteelVatBlockEntity vat && vat.isController()) {
            vat.getTank().fill(new FluidStack(Fluids.WATER, vat.getTank().getCapacity()), FluidAction.EXECUTE);
        }
        for (boolean west : SIDES) {
            for (boolean north : SIDES) {
                PlantBuilder q = b.mirrored(west, north);
                ReinforcedTankBlockEntity generator = generator(q);
                ReinforcedFluidTank contents = generator == null ? null : generator.vesselInventory();
                if (contents != null) {
                    contents.fill(new FluidStack(Fluids.WATER, contents.getCapacity() / 3), FluidAction.EXECUTE);
                }
                for (int x = TOWER_X - TOWER_REACH; north && x <= TOWER_X + TOWER_REACH; x++) {
                    for (int z = -TOWER_REACH; z <= TOWER_REACH; z++) {
                        if (isTowerPart(q, x, 0, z, false)) {
                            IFluidHandler basin = level.getCapability(Capabilities.FluidHandler.BLOCK,
                                    q.at(x, 0, z), null);
                            if (basin != null) {
                                basin.fill(new FluidStack(Fluids.WATER, CoolingTowerTuning.BASIN_CAPACITY / 2),
                                        FluidAction.EXECUTE);
                            }
                        }
                    }
                }
            }
        }
    }

    private static ReinforcedTankBlockEntity generator(PlantBuilder q) {
        return q.level.getBlockEntity(q.at(GENERATOR_X, 0, GENERATOR_Z)) instanceof ReinforcedTankBlockEntity tank
                ? tank.vessel() : null;
    }

    public static double totalStress(ServerLevel level, BlockPos origin) {
        double total = 0.0D;
        PlantBuilder b = new PlantBuilder(level, origin);
        for (boolean west : SIDES) {
            for (boolean north : SIDES) {
                PlantBuilder q = b.mirrored(west, north);
                for (int z : TURBINE_Z) {
                    if (level.getBlockEntity(q.at(HOOD_X, SHAFT_Y, z)) instanceof TurbineGeneratorBlockEntity hood) {
                        total += hood.rotor().stressUnits();
                    }
                }
            }
        }
        return total;
    }

    public static String describe(ServerLevel level, BlockPos origin) {
        PlantBuilder b = new PlantBuilder(level, origin);
        int running = 0;
        int steam = 0;
        double generatorKPa = 0.0D;
        double backKPa = 0.0D;
        double cooling = 0.0D;
        double coolingOut = 0.0D;
        int generators = 0;
        int condensers = 0;
        for (boolean west : SIDES) {
            for (boolean north : SIDES) {
                PlantBuilder q = b.mirrored(west, north);
                ReinforcedTankBlockEntity generator = generator(q);
                if (generator != null) {
                    generators++;
                    generatorKPa += generator.getPressure();
                }
                int chestX = HOOD_X + turbine().length() - 1;
                for (int z : TURBINE_Z) {
                    if (level.getBlockEntity(q.at(chestX, SHAFT_Y, z)) instanceof TurbineSteamChestBlockEntity chest
                            && chest.isAssembled()) {
                        steam += chest.steam().admitted();
                        running += level.getBlockEntity(q.at(HOOD_X, SHAFT_Y, z))
                                instanceof TurbineGeneratorBlockEntity hood && hood.getSpeed() != 0.0F ? 1 : 0;
                    }
                    if (level.getBlockEntity(q.at(HOOD_X, 0, z)) instanceof CondenserBlockEntity part
                            && part.controller() != null) {
                        condensers++;
                        backKPa += part.getPressure();
                        cooling += part.getCoolantFlow();
                        coolingOut += part.getCoolantOutletTemperature();
                    }
                }
            }
        }
        String core = "no core";
        if (level.getBlockEntity(origin) instanceof SteelVatBlockEntity vat && vat.isController()) {
            core = String.format(Locale.ROOT, "core %.0f C at %.1f MPa (%.1f%% power), %.0f mB/t round the loops, "
                    + "back at %.0f C", celsius(vat.getTemperature()), vat.getPressure() / 1000.0D,
                    ReactorTuning.reactivity(vat.getTemperature()) * 100.0D, vat.getLoopFlow(),
                    celsius(vat.getColdLegTemperature()));
        }
        StringBuilder towers = new StringBuilder();
        for (boolean west : SIDES) {
            PlantBuilder side = b.mirrored(west, false);
            if (level.getBlockEntity(side.at(TOWER_X, SPRAY_Y, 0)) instanceof CoolingTowerBlockEntity spray) {
                CoolingTowerBlockEntity basin = spray.basinBelow();
                towers.append(String.format(Locale.ROOT, "; %s tower draft %.0f%%, basin %.0f C", west ? "west" : "east",
                        spray.getDraft() * 100.0D, basin == null ? 0.0D : celsius(basin.getTemperature())));
            }
        }
        return String.format(Locale.ROOT, "Big reactor plant: %,.0f SU from %d of %d turbines (%s) on %d mB/t of steam; "
                + "%s; %d generators at %.1f MPa; %d condensers at %.1f kPa, %.0f mB/t of cooling water out at %.0f C%s",
                totalStress(level, origin), running, 4 * TURBINES_PER_GENERATOR, turbine(), steam, core, generators,
                generators == 0 ? 0.0D : generatorKPa / generators / 1000.0D, condensers,
                condensers == 0 ? 0.0D : backKPa / condensers, cooling,
                condensers == 0 ? 0.0D : celsius(coolingOut / condensers), towers);
    }

    private static double celsius(double kelvin) {
        return kelvin - WaterPhysics.ZERO_CELSIUS;
    }
}
