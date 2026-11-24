package net.multyfora.sta.reactor;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class ReactorFaults {

    public static final int POWER_RADIUS = 48;
    public static final double DEFAULT_BREAK_FLOW = 200.0D;

    private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> CUT_MOTORS = new HashMap<>();

    private ReactorFaults() {
    }

    public static int ejectRods(ServerLevel level, SteelVatBlockEntity vat) {
        SteelVatStructure.Shape shape = vat.getShape();
        int removed = 0;
        for (BlockPos pos : interior(shape)) {
            if (level.getBlockState(pos).getBlock() instanceof ControlRodBlock) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                removed++;
            }
        }
        return removed;
    }

    public static int scram(ServerLevel level, SteelVatBlockEntity vat) {
        SteelVatStructure.Shape shape = vat.getShape();
        BlockPos centre = shape.center();
        BlockState rod = SplittheAtom.CONTROL_ROD.get().defaultBlockState();
        int inserted = 0;
        for (int dx = -shape.radius(); dx <= shape.radius(); dx++) {
            for (int dz = -shape.radius(); dz <= shape.radius(); dz++) {
                if (!shape.isInterior(dx, dz) || !channel(level, shape, dx, dz)) {
                    continue;
                }
                for (int y = 1; y < shape.height(); y++) {
                    BlockPos pos = centre.offset(dx, y, dz);
                    if (level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, rod, Block.UPDATE_ALL);
                        inserted++;
                    }
                }
            }
        }
        return inserted;
    }

    private static boolean channel(ServerLevel level, SteelVatStructure.Shape shape, int dx, int dz) {
        BlockPos centre = shape.center();
        if (level.getBlockState(centre.offset(dx, shape.height(), dz)).getBlock() instanceof ControlRodGuideBlock) {
            return true;
        }
        for (int y = 1; y < shape.height(); y++) {
            if (level.getBlockState(centre.offset(dx, y, dz)).getBlock() instanceof ControlRodBlock) {
                return true;
            }
        }
        return false;
    }

    public static int cutPower(ServerLevel level, BlockPos around) {
        Map<BlockPos, Integer> cut = CUT_MOTORS.computeIfAbsent(level.dimension(), key -> new HashMap<>());
        int stopped = 0;
        for (BlockPos pos : BlockPos.betweenClosed(around.offset(-POWER_RADIUS, -16, -POWER_RADIUS),
                around.offset(POWER_RADIUS, 48, POWER_RADIUS))) {
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof CreativeMotorBlockEntity motor)) {
                continue;
            }
            int speed = motor.generatedSpeed.getValue();
            if (speed == 0) {
                continue;
            }
            cut.put(pos.immutable(), speed);
            motor.generatedSpeed.setValue(0);
            stopped++;
        }
        return stopped;
    }

    public static int restorePower(ServerLevel level) {
        Map<BlockPos, Integer> cut = CUT_MOTORS.remove(level.dimension());
        if (cut == null) {
            return 0;
        }
        int restored = 0;
        for (Map.Entry<BlockPos, Integer> entry : cut.entrySet()) {
            if (level.isLoaded(entry.getKey())
                    && level.getBlockEntity(entry.getKey()) instanceof CreativeMotorBlockEntity motor) {
                motor.generatedSpeed.setValue(entry.getValue());
                restored++;
            }
        }
        return restored;
    }

    public static void forget(ServerLevel level) {
        CUT_MOTORS.remove(level.dimension());
    }

    public static boolean ignite(ServerLevel level, BlockPos at) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2))) {
            HydrogenClouds.Cloud cloud = HydrogenClouds.cloudAt(level, pos);
            if (cloud != null && cloud.fraction() >= MeltdownTuning.HYDROGEN_FLAMMABLE) {
                HydrogenClouds.ignite(level, pos.immutable());
                return true;
            }
        }
        return false;
    }

    public static String air(ServerLevel level, BlockPos at) {
        HydrogenClouds.Cloud cloud = null;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(3, 4, 3))) {
            cloud = HydrogenClouds.cloudAt(level, pos);
            if (cloud != null) {
                break;
            }
        }
        if (cloud == null) {
            return "no hydrogen in the air";
        }
        return String.format(Locale.ROOT, "air holds %.0f mol H2 in %d blocks (%s), %.1f%%", cloud.moles(),
                cloud.volume(), cloud.open() ? "open to the sky" : "enclosed", cloud.fraction() * 100.0D);
    }

    public static void repair(ServerLevel level, SteelVatBlockEntity vat) {
        vat.setReliefFault(SteelVatBlockEntity.ReliefFault.NONE);
        vat.setBreakFlow(0.0D);
        restorePower(level);
    }

    public static String status(SteelVatBlockEntity vat) {
        return String.format(Locale.ROOT,
                "Reactor at %s: fission %.1f%%, decay heat %.2f%%, reactivity %.0f cents, period %s; "
                        + "water %.0f C at %.2f MPa, coolant %.0f%%, loop %.0f mB/t; "
                        + "fuel %.0f C, cladding %.0f C; %d rods, %d uncovered, %d burst, %d melted, core damage %.0f%%; "
                        + "H2 in vessel %.0f mol; relief %s%s%s",
                vat.getBlockPos().toShortString(), vat.getFissionRatio() * 100.0D, vat.getDecayRatio() * 100.0D,
                vat.getReactivity() * 100.0D, period(vat.getPeriod()), celsius(vat.getTemperature()),
                vat.getPressure() / 1000.0D, vat.getCoolantLevel() * 100.0D, vat.getLoopFlow(),
                celsius(vat.getPeakFuelTemperature()), celsius(vat.getPeakCladdingTemperature()), vat.getRodCount(),
                vat.getUncoveredRods(), vat.getBreachedRods(), vat.getMeltedRods(), vat.getCoreDamage() * 100.0D,
                vat.getHydrogen(), vat.isReliefStuck() ? "stuck open" : vat.isRelieving() ? "lifting" : "shut",
                vat.getReliefFault() == SteelVatBlockEntity.ReliefFault.NONE ? ""
                        : " (fault: " + vat.getReliefFault().name().toLowerCase(Locale.ROOT) + ")",
                vat.getBreakFlow() > 0.0D ? String.format(Locale.ROOT, "; break %.0f mB/t", vat.getBreakFlow())
                        : "");
    }

    private static String period(double seconds) {
        return Double.isFinite(seconds) && seconds > 0.0D && seconds < 999.0D
                ? String.format(Locale.ROOT, "%.1f s", seconds) : "stable";
    }

    private static double celsius(double kelvin) {
        return kelvin - WaterPhysics.ZERO_CELSIUS;
    }

    private static Iterable<BlockPos> interior(SteelVatStructure.Shape shape) {
        BlockPos centre = shape.center();
        java.util.List<BlockPos> cells = new java.util.ArrayList<>();
        for (int dx = -shape.radius(); dx <= shape.radius(); dx++) {
            for (int dz = -shape.radius(); dz <= shape.radius(); dz++) {
                if (shape.isInterior(dx, dz)) {
                    for (int y = 1; y < shape.height(); y++) {
                        cells.add(centre.offset(dx, y, dz));
                    }
                }
            }
        }
        return cells;
    }
}
