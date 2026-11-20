package net.multyfora.sta.compat.jei;

import com.simibubi.create.Create;
import com.simibubi.create.compat.jei.ConversionRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;

import java.util.List;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeRegistration;

import net.multyfora.sta.compat.GeigerDiscConversion;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

@JeiPlugin
public class CreateConversionJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath("sta_create_conversion", "jei");

    private static final RecipeType<RecipeHolder<ConversionRecipe>> MYSTERY_CONVERSION =
            RecipeType.createRecipeHolderType(Create.asResource("mystery_conversion"));

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ConversionRecipe recipe = new StandardProcessingRecipe.Builder<>(ConversionRecipe::new, GeigerDiscConversion.ID)
                .withItemIngredients(Ingredient.of(GeigerDiscConversion.inputs().stream()))
                .withSingleItemOutput(GeigerDiscConversion.output())
                .build();
        registration.addRecipes(MYSTERY_CONVERSION, List.of(new RecipeHolder<>(GeigerDiscConversion.ID, recipe)));
    }
}
