package net.multyfora.sta.mixin;

import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;

import org.spongepowered.asm.mixin.Mixin;

import net.multyfora.sta.fuel.Enrichment;

import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

@Mixin(value = MechanicalCraftingRecipe.class, remap = false)
public abstract class MechanicalCraftingRecipeMixin extends ShapedRecipe {

    private MechanicalCraftingRecipeMixin(String group, CraftingBookCategory category, ShapedRecipePattern pattern,
            ItemStack result, boolean showNotification) {
        super(group, category, pattern, result, showNotification);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        Enrichment.average(input.items(), result);
        return result;
    }
}
