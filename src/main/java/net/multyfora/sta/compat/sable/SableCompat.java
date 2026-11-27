package net.multyfora.sta.compat.sable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.multyfora.sta.nuke.Emp;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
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
}
