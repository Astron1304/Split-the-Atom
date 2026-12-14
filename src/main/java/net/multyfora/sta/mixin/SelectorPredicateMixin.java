package net.multyfora.sta.mixin;

import java.util.function.Predicate;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.multyfora.sta.model.CachedPredicate;

import net.minecraft.client.renderer.block.model.multipart.Selector;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

@Mixin(value = Selector.class, remap = false)
public abstract class SelectorPredicateMixin {

    @Unique
    private volatile CachedPredicate sta$predicate;

    @Inject(method = "getPredicate", at = @At("HEAD"), cancellable = true)
    private void sta$cachedPredicate(StateDefinition<Block, BlockState> definition,
            CallbackInfoReturnable<Predicate<BlockState>> cir) {
        CachedPredicate cached = sta$predicate;
        if (cached != null && cached.definition() == definition) {
            cir.setReturnValue(cached.predicate());
        }
    }

    @Inject(method = "getPredicate", at = @At("RETURN"))
    private void sta$keepPredicate(StateDefinition<Block, BlockState> definition,
            CallbackInfoReturnable<Predicate<BlockState>> cir) {
        sta$predicate = new CachedPredicate(definition, cir.getReturnValue());
    }
}
