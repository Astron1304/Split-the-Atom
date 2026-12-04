package net.multyfora.sta.compat.sable;

import javax.annotation.Nullable;

import org.joml.Vector3d;

import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;

import net.multyfora.sta.bomb.NuclearBombBlock;
import net.multyfora.sta.bomb.NuclearBombBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public final class BombImpactCallback implements BlockSubLevelCollisionCallback {

    public static final BombImpactCallback INSTANCE = new BombImpactCallback();
    private static final double TRIGGER_VELOCITY = 3.0D;

    private BombImpactCallback() {
    }

    @Override
    public CollisionResult sable$onCollision(BlockPos pos, @Nullable BlockPos other, Vector3d hit, double impactVelocity) {
        if (impactVelocity < TRIGGER_VELOCITY) {
            return CollisionResult.NONE;
        }
        SubLevelPhysicsSystem system = SubLevelPhysicsSystem.getCurrentlySteppingSystem();
        if (system == null) {
            return CollisionResult.NONE;
        }
        ServerLevel level = system.getLevel();
        NuclearBombBlockEntity bomb = NuclearBombBlock.bombAt(level, pos);
        if (bomb != null) {
            bomb.impact();
        }
        return CollisionResult.NONE;
    }
}
