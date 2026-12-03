package net.multyfora.sta.compat.sable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import org.joml.Vector3d;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

public final class SableThrust {

    private record Key(UUID subLevel, Vec3 point, Vec3 direction) {
    }

    private record Push(Vector3d point, Vector3d force, long until) {
    }

    private static final Map<ServerLevel, Map<Key, Push>> PUSHES = new WeakHashMap<>();

    private SableThrust() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(SableThrust::onPrePhysicsTick);
        NeoForge.EVENT_BUS.addListener(SableThrust::onLevelUnload);
    }

    static void push(ServerLevel level, Vec3 at, Vec3 force, int ticks) {
        if (force.lengthSqr() <= 0.0D || !(Sable.HELPER.getContaining(level, at) instanceof ServerSubLevel subLevel)
                || subLevel.isRemoved()) {
            return;
        }
        Key key = new Key(subLevel.getUniqueId(), at, force.normalize());
        PUSHES.computeIfAbsent(level, ignored -> new HashMap<>()).put(key,
                new Push(JOMLConversion.toJOML(at), JOMLConversion.toJOML(force), level.getGameTime() + ticks));
    }

    private static void onPrePhysicsTick(ForgeSablePrePhysicsTickEvent event) {
        ServerLevel level = event.getPhysicsSystem().getLevel();
        Map<Key, Push> pushes = PUSHES.get(level);
        if (pushes == null) {
            return;
        }
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        long now = level.getGameTime();
        double dt = event.getTimeStep();
        Iterator<Map.Entry<Key, Push>> it = pushes.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Key, Push> entry = it.next();
            Push push = entry.getValue();
            SubLevel found = container == null ? null : container.getSubLevel(entry.getKey().subLevel());
            if (push.until() < now || !(found instanceof ServerSubLevel subLevel) || subLevel.isRemoved()) {
                it.remove();
                continue;
            }
            subLevel.getOrCreateQueuedForceGroup(ForceGroups.PROPULSION.get())
                    .applyAndRecordPointForce(new Vector3d(push.point()), push.force().mul(dt, new Vector3d()));
        }
        if (pushes.isEmpty()) {
            PUSHES.remove(level);
        }
    }

    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            PUSHES.remove(level);
        }
    }
}
