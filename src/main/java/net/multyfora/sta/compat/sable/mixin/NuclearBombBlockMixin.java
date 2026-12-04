package net.multyfora.sta.compat.sable.mixin;

import org.spongepowered.asm.mixin.Mixin;

import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;

import net.multyfora.sta.bomb.NuclearBombBlock;
import net.multyfora.sta.compat.sable.BombImpactCallback;

@Mixin(NuclearBombBlock.class)
public abstract class NuclearBombBlockMixin implements BlockWithSubLevelCollisionCallback {

    @Override
    public BlockSubLevelCollisionCallback sable$getCallback() {
        return BombImpactCallback.INSTANCE;
    }
}
