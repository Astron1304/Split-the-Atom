package net.multyfora.sta.compat.sable;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import org.joml.Matrix4d;

import net.multyfora.sta.nuke.Emp;
import net.multyfora.sta.radiation.MovingFrame;
import net.multyfora.sta.radiation.SourceCache;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

public final class SableCompat {

    private static final boolean LOADED = ModList.get().isLoaded("sable");

    private SableCompat() {
    }

    public static boolean loaded() {
        return LOADED;
    }

    public static Vec3 toWorld(@Nullable Level level, Vec3 pos) {
        return LOADED && level != null ? SableBridge.toWorld(level, pos) : pos;
    }

    public static Vec3 toWorldNormal(@Nullable Level level, Vec3 at, Vec3 normal) {
        return LOADED && level != null ? SableBridge.toWorldNormal(level, at, normal) : normal;
    }

    @Nullable
    public static Matrix4d renderMatrix(@Nullable Level level, Vec3 pos) {
        return LOADED && level != null ? SableBridge.renderMatrix(level, pos) : null;
    }

    public static Vec3 toLocal(@Nullable Level level, Vec3 inside, Vec3 world) {
        return LOADED && level != null ? SableBridge.toLocal(level, inside, world) : world;
    }

    public static Vec3 toPlot(@Nullable Level level, Vec3 world) {
        return LOADED && level != null ? SableBridge.toPlot(level, world) : world;
    }

    public static boolean onSubLevel(@Nullable Level level, Vec3 pos) {
        return LOADED && level != null && SableBridge.onSubLevel(level, pos);
    }

    public static void registerEvents() {
        if (LOADED) {
            SableThrust.register();
        }
    }

    public static void thrust(ServerLevel level, Vec3 at, Vec3 force, int ticks) {
        if (LOADED) {
            SableThrust.push(level, at, force, ticks);
        }
    }

    public static void push(ServerLevel level, Vec3 centre, float power, double radius, Set<UUID> struck) {
        if (LOADED) {
            SableBridge.push(level, centre, power, radius, struck);
        }
    }

    public static void empZones(ServerLevel level, Vec3 centre, double radius, List<Emp.Zone> zones,
            List<LevelChunk> chunks) {
        if (LOADED) {
            SableBridge.empZones(level, centre, radius, zones, chunks);
        }
    }

    @Nullable
    public static UUID launch(ServerLevel level, BlockPos anchor, Collection<BlockPos> blocks, Vec3 velocity,
            Vec3 spin) {
        return LOADED ? SableBridge.launch(level, anchor, blocks, velocity, spin) : null;
    }

    @Nullable
    public static Vec3 position(ServerLevel level, UUID id) {
        return LOADED ? SableBridge.position(level, id) : null;
    }

    public static boolean remove(ServerLevel level, UUID id) {
        return LOADED && SableBridge.remove(level, id);
    }

    public static void radiationSources(ServerLevel level, AABB area, List<SourceCache.Point> into) {
        if (LOADED) {
            SableRadiation.sources(level, area, into);
        }
    }

    public static void radiationFrames(ServerLevel level, AABB area, List<MovingFrame> into) {
        if (LOADED) {
            SableRadiation.frames(level, area, into);
        }
    }
}
