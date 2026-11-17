package net.multyfora.sta.compat.simulated.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.tterrag.registrate.util.entry.ItemEntry;

import dev.simulated_team.simulated.content.items.rope.RopeItem.ClientRopeItemHandler;

import net.multyfora.sta.compat.simulated.SteelCableItem;

import net.minecraft.world.item.ItemStack;

@Mixin(value = ClientRopeItemHandler.class, remap = false)
public abstract class ClientRopeItemHandlerMixin {

    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/tterrag/registrate/util/entry/ItemEntry;isIn(Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean sta$previewSteelCable(ItemEntry<?> coupling, ItemStack stack) {
        return coupling.isIn(stack) || stack.getItem() instanceof SteelCableItem;
    }
}
