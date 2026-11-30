package net.multyfora.sta.reactor;

import static net.multyfora.sta.reactor.MeltdownTuning.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.multyfora.sta.reactor.corium.CoriumBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class HydrogenClouds {

    private static final Map<ResourceKey<Level>, List<Cloud>> CLOUDS = new HashMap<>();
    private static final int SEARCH_REACH = 3;

    private HydrogenClouds() {
    }

    public static final class Cloud {
        private final BlockPos anchor;
        private Set<BlockPos> cells = Set.of();
        private double moles;
        private boolean open;
        private boolean ignition;
        private Vec3 top;
        private int rescan;

        private Cloud(BlockPos anchor) {
            this.anchor = anchor;
            this.top = Vec3.atCenterOf(anchor);
        }

        public double moles() {
            return moles;
        }

        public boolean open() {
            return open;
        }

        public int volume() {
            return Math.max(1, cells.size());
        }

        public double fraction() {
            return open ? 0.0D : Math.min(1.0D, moles * HYDROGEN_MOLAR_VOLUME / volume());
        }
    }

    public static void release(ServerLevel level, BlockPos at, double moles) {
        if (moles <= 0.0D) {
            return;
        }
        BlockPos anchor = openCell(level, at);
        if (anchor == null) {
            return;
        }
        Cloud cloud = cloudAt(level, anchor);
        if (cloud == null) {
            cloud = new Cloud(anchor);
            survey(level, cloud);
            CLOUDS.computeIfAbsent(level.dimension(), key -> new ArrayList<>()).add(cloud);
        }
        cloud.moles += moles;
    }

    private static BlockPos openCell(ServerLevel level, BlockPos at) {
        for (int up = 0; up <= 4; up++) {
            if (gasCell(level, at.above(up))) {
                return at.above(up);
            }
        }
        for (int reach = 1; reach <= SEARCH_REACH; reach++) {
            for (int up = 0; up <= 4; up++) {
                for (int dx = -reach; dx <= reach; dx++) {
                    for (int dz = -reach; dz <= reach; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != reach) {
                            continue;
                        }
                        BlockPos pos = at.offset(dx, up, dz);
                        if (gasCell(level, pos)) {
                            return pos;
                        }
                    }
                }
            }
        }
        return null;
    }

    public static double fractionAt(ServerLevel level, BlockPos at) {
        Cloud cloud = cloudAt(level, at);
        return cloud == null ? 0.0D : cloud.fraction();
    }

    public static Cloud cloudAt(ServerLevel level, BlockPos at) {
        List<Cloud> clouds = CLOUDS.get(level.dimension());
        if (clouds == null) {
            return null;
        }
        for (Cloud cloud : clouds) {
            if (cloud.cells.contains(at) || cloud.cells.contains(at.above()) || cloud.anchor.equals(at)) {
                return cloud;
            }
        }
        return null;
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<Cloud> clouds = CLOUDS.get(level.dimension());
        if (clouds == null || clouds.isEmpty()) {
            return;
        }
        for (Iterator<Cloud> it = clouds.iterator(); it.hasNext(); ) {
            Cloud cloud = it.next();
            if (!level.isLoaded(cloud.anchor)) {
                continue;
            }
            if (--cloud.rescan <= 0) {
                if (!gasCell(level, cloud.anchor)) {
                    it.remove();
                    continue;
                }
                survey(level, cloud);
            }
            cloud.moles *= Math.exp(-1.0D / (cloud.open ? HYDROGEN_OPEN_TAU : HYDROGEN_ENCLOSED_TAU));
            if (cloud.moles < HYDROGEN_FORGET) {
                it.remove();
                continue;
            }
            if (level.getGameTime() % 20L == 0L) {
                if (cloud.open) {
                    flare(level, cloud);
                } else if (shouldIgnite(level, cloud)) {
                    burn(level, cloud);
                }
            }
        }
    }

    public static void ignite(ServerLevel level, BlockPos at) {
        BlockPos cell = openCell(level, at);
        Cloud cloud = cell == null ? null : cloudAt(level, cell);
        if (cloud != null && cloud.fraction() >= HYDROGEN_FLAMMABLE) {
            burn(level, cloud);
        }
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            CLOUDS.remove(level.dimension());
        }
    }

    private static boolean shouldIgnite(ServerLevel level, Cloud cloud) {
        double fraction = cloud.fraction();
        if (fraction < HYDROGEN_FLAMMABLE || fraction > HYDROGEN_UPPER_LIMIT) {
            return false;
        }
        return cloud.ignition || fraction >= HYDROGEN_SPARK && level.random.nextDouble() < SPARK_CHANCE_PER_SECOND;
    }

    private static void burn(ServerLevel level, Cloud cloud) {
        double fraction = cloud.fraction();
        boolean detonation = fraction >= HYDROGEN_DETONATION;
        double energy = cloud.moles * HYDROGEN_HEAT_KJ * (detonation ? 1.0D : DEFLAGRATION_YIELD);
        cloud.moles = 0.0D;
        Vec3 at = cloud.top;
        float power = explosionPower(energy);
        ReactorAccidents.explode(level, at, power, true);
        MeltdownVisuals.fireball(level, at, power, detonation);
        for (BlockPos cell : cloud.cells) {
            if (level.random.nextInt(24) == 0) {
                level.sendParticles(ParticleTypes.FLAME, cell.getX() + 0.5D, cell.getY() + 0.5D, cell.getZ() + 0.5D,
                        2, 0.4D, 0.4D, 0.4D, 0.05D);
            }
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS,
                4.0F, detonation ? 0.6F : 0.9F);
        cloud.rescan = 0;
    }

    private static void flare(ServerLevel level, Cloud cloud) {
        if (!cloud.ignition || cloud.moles < HYDROGEN_FORGET * 50.0D) {
            return;
        }
        Vec3 at = Vec3.atCenterOf(cloud.anchor);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 4, 0.3D, 0.3D, 0.3D, 0.02D);
    }

    private static void survey(ServerLevel level, Cloud cloud) {
        Set<BlockPos> cells = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(cloud.anchor);
        cells.add(cloud.anchor);
        int sky = 0;
        boolean ignition = false;
        int highest = Integer.MIN_VALUE;
        while (!frontier.isEmpty()) {
            BlockPos cell = frontier.poll();
            if (level.canSeeSky(cell)) {
                sky++;
            }
            highest = Math.max(highest, cell.getY());
            for (Direction direction : Direction.values()) {
                BlockPos next = cell.relative(direction);
                if (!level.isLoaded(next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (!ignition && ignites(state)) {
                    ignition = true;
                }
                if (cells.size() < HYDROGEN_FILL_LIMIT && !cells.contains(next) && passable(level, next, state)) {
                    cells.add(next);
                    frontier.add(next);
                }
            }
        }
        boolean open = cells.size() >= HYDROGEN_FILL_LIMIT || sky > HYDROGEN_OPEN_SHARE * cells.size();
        double x = 0.0D;
        double z = 0.0D;
        int count = 0;
        for (BlockPos cell : cells) {
            if (cell.getY() == highest) {
                x += cell.getX() + 0.5D;
                z += cell.getZ() + 0.5D;
                count++;
            }
        }
        cloud.cells = cells;
        cloud.open = open;
        cloud.ignition = ignition || ignites(level.getBlockState(cloud.anchor));
        cloud.top = count > 0 ? new Vec3(x / count, highest + 0.5D, z / count) : Vec3.atCenterOf(cloud.anchor);
        cloud.rescan = HYDROGEN_RESCAN;
    }

    private static boolean gasCell(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && passable(level, pos, level.getBlockState(pos));
    }

    private static boolean passable(ServerLevel level, BlockPos pos, BlockState state) {
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean ignites(BlockState state) {
        if (state.is(BlockTags.FIRE) || state.getBlock() instanceof TorchBlock) {
            return true;
        }
        if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) {
            return true;
        }
        if (state.getBlock() instanceof CoriumBlock && state.getValue(CoriumBlock.MOLTEN)) {
            return true;
        }
        FluidState fluid = state.getFluidState();
        return fluid.is(Fluids.LAVA) || fluid.is(Fluids.FLOWING_LAVA);
    }
}
