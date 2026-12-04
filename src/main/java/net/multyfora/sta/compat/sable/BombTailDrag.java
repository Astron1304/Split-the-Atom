package net.multyfora.sta.compat.sable;

import org.joml.Vector3d;
import org.joml.Vector3dc;

import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import dev.ryanhcode.sable.api.physics.force.QueuedForceGroup;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

import net.multyfora.sta.bomb.NuclearBombBlockEntity;
import net.multyfora.sta.bomb.NuclearBombTier;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class BombTailDrag {

    private static final double GRAVITY = 9.81D;
    private static final double AXIAL_TERMINAL = 150.0D;
    private static final double FIN_TERMINAL = 28.0D;
    private static final double MIN_SPEED = 0.05D;

    private BombTailDrag() {
    }

    public static void apply(NuclearBombBlockEntity bomb, ServerSubLevel subLevel, RigidBodyHandle handle, double dt) {
        if (bomb.isRemoved() || !handle.isValid()) {
            return;
        }
        NuclearBombTier tier = bomb.tier();
        Direction facing = bomb.facing();
        Pose3dc pose = subLevel.logicalPose();
        Vector3dc linear = handle.getLinearVelocity();
        Vector3dc angular = handle.getAngularVelocity();
        Vec3 centre = Vec3.atCenterOf(bomb.getBlockPos());
        Vector3d axis = JOMLConversion.toJOML(tier.nose(facing));
        double mass = tier.cells().size() + 1.0D;
        double finCoefficient = mass * GRAVITY / (FIN_TERMINAL * FIN_TERMINAL);
        double axialCoefficient = mass * GRAVITY / (AXIAL_TERMINAL * AXIAL_TERMINAL);

        Vector3d tail = JOMLConversion.toJOML(centre.add(tier.tail(facing)));
        Vector3d flow = localFlow(subLevel, pose, linear, angular, tail);
        double density = DimensionPhysicsData.getAirPressure(subLevel.getLevel(), pose.transformPosition(tail, new Vector3d()));
        Vector3d cross = flow.sub(axis.mul(flow.dot(axis), new Vector3d()), new Vector3d());
        push(subLevel, tail, cross, finCoefficient * density * dt);

        Vector3d body = JOMLConversion.toJOML(centre.add(tier.body(facing)));
        flow = localFlow(subLevel, pose, linear, angular, body);
        Vector3d along = axis.mul(flow.dot(axis), new Vector3d());
        push(subLevel, body, along, axialCoefficient * density * dt);
    }

    private static Vector3d localFlow(ServerSubLevel subLevel, Pose3dc pose, Vector3dc linear, Vector3dc angular,
            Vector3dc point) {
        Vector3d arm = pose.transformPosition(point, new Vector3d()).sub(pose.position());
        Vector3d velocity = angular.cross(arm, new Vector3d()).add(linear);
        return pose.transformNormalInverse(velocity, velocity);
    }

    private static void push(ServerSubLevel subLevel, Vector3dc point, Vector3dc velocity, double scale) {
        double speed = velocity.length();
        if (speed < MIN_SPEED || scale <= 0.0D) {
            return;
        }
        Vector3d impulse = velocity.mul(-scale * speed, new Vector3d());
        QueuedForceGroup drag = subLevel.getOrCreateQueuedForceGroup(ForceGroups.DRAG.get());
        drag.applyAndRecordPointForce(new Vector3d(point), impulse);
    }
}
