package net.multyfora.sta.compat.simulated.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.simulated_team.simulated.content.items.rope.RopeItem.RopeItem;

import net.multyfora.sta.cable.CableConnectorBlockEntity;
import net.multyfora.sta.compat.simulated.SteelCableItem;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;

@Mixin(value = RopeItem.class, remap = false)
public abstract class RopeItemMixin {

    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void sta$keepRopeOffCableConnectors(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (!((Object) this instanceof SteelCableItem)
                && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof CableConnectorBlockEntity) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @ModifyArg(method = "attachRope", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),
            index = 2)
    private SoundEvent sta$steelPlaceSound(SoundEvent sound) {
        return (Object) this instanceof SteelCableItem ? SoundEvents.CHAIN_PLACE : sound;
    }
}
