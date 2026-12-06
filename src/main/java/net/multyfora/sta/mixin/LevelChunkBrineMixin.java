package net.multyfora.sta.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.multyfora.sta.fluid.Brinelogging;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

@Mixin(value = LevelChunk.class, remap = false)
public abstract class LevelChunkBrineMixin {

    @ModifyVariable(method = "setBlockState", at = @At("HEAD"), argsOnly = true)
    private BlockState sta$dryStateHoldsNoBrine(BlockState state) {
        return Brinelogging.dropStaleBrine(state);
    }
}
