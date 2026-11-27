package net.multyfora.sta.compat.sable.mixin;

import org.spongepowered.asm.mixin.Mixin;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;

import net.multyfora.sta.bomb.NuclearBombBlockEntity;
import net.multyfora.sta.compat.sable.BombTailDrag;

@Mixin(NuclearBombBlockEntity.class)
public abstract class NuclearBombBlockEntityMixin implements BlockEntitySubLevelActor {

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double timeStep) {
        BombTailDrag.apply((NuclearBombBlockEntity) (Object) this, subLevel, handle, timeStep);
    }
}
