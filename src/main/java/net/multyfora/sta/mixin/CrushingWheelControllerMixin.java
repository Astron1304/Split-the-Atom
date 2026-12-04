package net.multyfora.sta.mixin;

import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingInventory;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.multyfora.sta.fuel.Enrichment;

import net.minecraft.world.item.ItemStack;

@Mixin(value = CrushingWheelControllerBlockEntity.class, remap = false)
public abstract class CrushingWheelControllerMixin {

    @Shadow
    public ProcessingInventory inventory;

    @Unique
    private ItemStack sta$input = ItemStack.EMPTY;

    @Inject(method = "applyRecipe", at = @At("HEAD"))
    private void sta$rememberInput(CallbackInfo ci) {
        sta$input = inventory.getStackInSlot(0).copy();
    }

    @Inject(method = "applyRecipe", at = @At("TAIL"))
    private void sta$keepEnrichment(CallbackInfo ci) {
        for (int slot = 1; slot < inventory.getSlots(); slot++) {
            Enrichment.copy(sta$input, inventory.getStackInSlot(slot));
        }
        sta$input = ItemStack.EMPTY;
    }
}
