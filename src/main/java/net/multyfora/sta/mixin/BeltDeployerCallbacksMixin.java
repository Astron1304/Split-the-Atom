package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.multyfora.sta.fuel.Enrichment;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;

@Mixin(value = BeltDeployerCallbacks.class, remap = false)
public abstract class BeltDeployerCallbacksMixin {

    @WrapOperation(method = "activate", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/recipe/RecipeApplier;applyRecipeOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/Recipe;Z)Ljava/util/List;"))
    private static List<ItemStack> sta$addPelletEnrichment(Level level, ItemStack stackIn, Recipe<?> recipe,
            boolean returnProcessingRemainder, Operation<List<ItemStack>> original,
            @Local(argsOnly = true) DeployerBlockEntity deployer) {
        List<ItemStack> results = original.call(level, stackIn, recipe, returnProcessingRemainder);
        ItemStack held = deployer.getPlayer().getMainHandItem();
        for (ItemStack result : results) {
            Enrichment.addPellet(result, held);
        }
        return results;
    }
}
