package net.multyfora.sta.siren;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import javax.annotation.Nullable;

import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.nuke.NukeScale;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class NukeWarnings {

    public static final int HOLD_TICKS = 40;
    public static final int AFTERMATH_TICKS = 30 * 20;
    private static final double MIN_RADIUS = 160.0D;
    private static final double RADIUS_PER_GLASS = 2.0D;

    private static final Map<ResourceKey<Level>, Map<Vec3, Threat>> THREATS = new HashMap<>();

    public record Threat(Vec3 pos, double radius, long until) {
    }

    private NukeWarnings() {
    }

    public static double warningRadius(double power) {
        return Math.max(MIN_RADIUS, NukeScale.GLASS * NukeScale.scale(power) * RADIUS_PER_GLASS);
    }

    public static void report(ServerLevel level, Vec3 at, double power, int ticks) {
        Vec3 pos = SableCompat.toWorld(level, at);
        long until = level.getGameTime() + ticks;
        double radius = warningRadius(power);
        THREATS.computeIfAbsent(level.dimension(), key -> new HashMap<>()).merge(pos, new Threat(pos, radius, until),
                (old, next) -> new Threat(pos, Math.max(old.radius, next.radius), Math.max(old.until, next.until)));
    }

    @Nullable
    public static Threat nearest(ServerLevel level, Vec3 at) {
        Vec3 from = SableCompat.toWorld(level, at);
        Map<Vec3, Threat> threats = THREATS.get(level.dimension());
        if (threats == null || threats.isEmpty()) {
            return null;
        }
        long now = level.getGameTime();
        Threat best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Iterator<Threat> it = threats.values().iterator(); it.hasNext(); ) {
            Threat threat = it.next();
            if (threat.until < now) {
                it.remove();
                continue;
            }
            double distance = threat.pos.distanceTo(from);
            if (distance <= threat.radius && distance < bestDistance) {
                best = threat;
                bestDistance = distance;
            }
        }
        return best;
    }

    public static void clear() {
        THREATS.clear();
    }
}
