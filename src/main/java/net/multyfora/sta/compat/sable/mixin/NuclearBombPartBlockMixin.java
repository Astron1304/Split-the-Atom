package net.multyfora.sta.compat.sable.mixin;

import org.spongepowered.asm.mixin.Mixin;

import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;

import net.multyfora.sta.bomb.NuclearBombPartBlock;
import net.multyfora.sta.compat.sable.BombImpactCallback;

@Mixin(NuclearBombPartBlock.class)
public abstract class NuclearBombPartBlockMixin implements BlockWithSubLevelCollisionCallback {

    @Override
    public BlockSubLevelCollisionCallback sable$getCallback() {
        return BombImpactCallback.INSTANCE;
    }
}
