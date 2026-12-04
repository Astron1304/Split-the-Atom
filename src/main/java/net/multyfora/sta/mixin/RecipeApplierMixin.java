package net.multyfora.sta.mixin;

import com.simibubi.create.foundation.recipe.RecipeApplier;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.multyfora.sta.fuel.Enrichment;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;

@Mixin(value = RecipeApplier.class, remap = false)
public abstract class RecipeApplierMixin {

    @Inject(method = "applyRecipeOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/Recipe;Z)Ljava/util/List;",
            at = @At("RETURN"))
    private static void sta$keepEnrichment(Level level, ItemStack stackIn, Recipe<?> recipe,
            boolean returnProcessingRemainder, CallbackInfoReturnable<List<ItemStack>> cir) {
        for (ItemStack result : cir.getReturnValue()) {
            Enrichment.copy(stackIn, result);
        }
    }
}
