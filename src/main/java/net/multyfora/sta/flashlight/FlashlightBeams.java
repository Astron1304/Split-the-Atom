package net.multyfora.sta.flashlight;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class FlashlightBeams {

    private static final double RANGE_BASE = 6.0D;
    private static final double RANGE_PER_LEVEL = 1.6D;
    private static final double HALF_ANGLE = 20.0D;
    private static final double CORE_ANGLE = 13.0D;
    private static final double EDGE_DIMMING = 6.0D;
    private static final double FADE_START = 0.7D;
    private static final double MIN_RADIUS = 1.5D;
    private static final double MIN_DISTANCE = 1.0D;
    private static final double BEHIND = -0.5D;
    private static final int MAX_VISITED = 12000;
    private static final double TAN_HALF = Math.tan(Math.toRadians(HALF_ANGLE));
    private static final double TAN_CORE = Math.tan(Math.toRadians(CORE_ANGLE));
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final long STALE_TICKS = 2L;
    private static final Map<UUID, Beam> BEAMS = new HashMap<>();

    private record Beam(ResourceKey<Level> dimension, Set<BlockPos> lights, long seen) {
    }

    private FlashlightBeams() {
    }

    public static void shine(ServerPlayer player, int brightness) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        Beam previous = BEAMS.get(player.getUUID());
        if (previous != null && previous.seen() == now && previous.dimension() == level.dimension()) {
            return;
        }
        Map<BlockPos, Integer> lights = cone(level, player.getEyePosition(), player.getViewVector(1.0F),
                range(brightness), brightness);
        if (lights.isEmpty()) {
            BEAMS.remove(player.getUUID());
            clearIfDark(level, previous, Set.of());
            return;
        }
        BEAMS.put(player.getUUID(), new Beam(level.dimension(), Set.copyOf(lights.keySet()), now));
        lights.forEach((pos, light) -> place(level, pos, light));
        clearIfDark(level, previous, lights.keySet());
    }

    private static double range(int brightness) {
        return RANGE_BASE + brightness * RANGE_PER_LEVEL;
    }

    private static Map<BlockPos, Integer> cone(ServerLevel level, Vec3 eye, Vec3 look, double range,
            int brightness) {
        Map<BlockPos, Integer> lights = new HashMap<>();
        Long2BooleanOpenHashMap open = new Long2BooleanOpenHashMap();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        long start = BlockPos.containing(eye).asLong();
        if (!open(level, start, open)) {
            return lights;
        }
        seen.add(start);
        queue.enqueue(start);
        while (!queue.isEmpty() && seen.size() < MAX_VISITED) {
            long packed = queue.dequeueLong();
            boolean surface = false;
            for (Direction direction : DIRECTIONS) {
                long next = BlockPos.offset(packed, direction);
                if (!open(level, next, open)) {
                    surface = true;
                } else if (seen.add(next) && inCone(eye, look, range, next)) {
                    queue.enqueue(next);
                }
            }
            int x = BlockPos.getX(packed);
            int y = BlockPos.getY(packed);
            int z = BlockPos.getZ(packed);
            if (surface && ((x + y + z) & 1) == 0) {
                int light = light(eye, look, range, brightness, x, y, z);
                if (light > 0) {
                    lights.put(new BlockPos(x, y, z), light);
                }
            }
        }
        return lights;
    }

    private static boolean inCone(Vec3 eye, Vec3 look, double range, long packed) {
        double dx = BlockPos.getX(packed) + 0.5D - eye.x;
        double dy = BlockPos.getY(packed) + 0.5D - eye.y;
        double dz = BlockPos.getZ(packed) + 0.5D - eye.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double along = dx * look.x + dy * look.y + dz * look.z;
        return distance <= range && along > BEHIND && perpendicular(distance, along) <= radius(along, TAN_HALF);
    }

    private static int light(Vec3 eye, Vec3 look, double range, int brightness, int x, int y, int z) {
        double dx = x + 0.5D - eye.x;
        double dy = y + 0.5D - eye.y;
        double dz = z + 0.5D - eye.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < MIN_DISTANCE) {
            return 0;
        }
        double along = dx * look.x + dy * look.y + dz * look.z;
        double outer = radius(along, TAN_HALF);
        double core = Math.max(MIN_RADIUS * CORE_ANGLE / HALF_ANGLE, along * TAN_CORE);
        double edge = Mth.clamp((perpendicular(distance, along) - core) / (outer - core), 0.0D, 1.0D);
        double fade = Mth.clamp((distance / range - FADE_START) / (1.0D - FADE_START), 0.0D, 1.0D);
        return Mth.clamp((int) Math.round(brightness - EDGE_DIMMING * (edge + fade)), 0, 15);
    }

    private static double perpendicular(double distance, double along) {
        return Math.sqrt(Math.max(0.0D, distance * distance - along * along));
    }

    private static double radius(double along, double tan) {
        return Math.max(MIN_RADIUS, along * tan);
    }

    private static boolean open(ServerLevel level, long packed, Long2BooleanOpenHashMap cache) {
        if (cache.containsKey(packed)) {
            return cache.get(packed);
        }
        boolean open = canHold(level, BlockPos.of(packed));
        cache.put(packed, open);
        return open;
    }

    public static boolean isLit(ServerLevel level, BlockPos pos) {
        long now = level.getGameTime();
        boolean lit = false;
        Iterator<Beam> beams = BEAMS.values().iterator();
        while (beams.hasNext()) {
            Beam beam = beams.next();
            if (beam.dimension() != level.dimension()) {
                continue;
            }
            if (beam.seen() < now - STALE_TICKS || beam.seen() > now) {
                beams.remove();
            } else if (beam.lights().contains(pos)) {
                lit = true;
            }
        }
        return lit;
    }

    public static void clear(ServerLevel level) {
        BEAMS.values().removeIf(beam -> beam.dimension() == level.dimension());
    }

    private static boolean canHold(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.is(FlashlightRegistry.LIGHT.get())
                || (state.is(Blocks.WATER) && state.getFluidState().isSource());
    }

    private static void place(ServerLevel level, BlockPos pos, int light) {
        BlockState state = level.getBlockState(pos);
        BlockState lit;
        if (state.is(FlashlightRegistry.LIGHT.get())) {
            if (state.getValue(FlashlightLightBlock.LEVEL) == light) {
                return;
            }
            lit = state.setValue(FlashlightLightBlock.LEVEL, light);
        } else {
            lit = FlashlightRegistry.LIGHT.get().defaultBlockState()
                    .setValue(FlashlightLightBlock.LEVEL, light)
                    .setValue(FlashlightLightBlock.WATERLOGGED, state.is(Blocks.WATER));
        }
        level.setBlock(pos, lit, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void clearIfDark(ServerLevel current, Beam beam, Set<BlockPos> keep) {
        if (beam == null) {
            return;
        }
        ServerLevel level = current.getServer().getLevel(beam.dimension());
        if (level == null) {
            return;
        }
        boolean sameLevel = level == current;
        for (BlockPos pos : beam.lights()) {
            if (sameLevel && keep.contains(pos) || !level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(FlashlightRegistry.LIGHT.get()) && !isLit(level, pos)) {
                FlashlightLightBlock.clear(level, pos, state);
            }
        }
    }
}
