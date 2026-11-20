package net.multyfora.sta.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.compat.CentrifugeRecipe;

import net.minecraft.resources.ResourceLocation;

import net.neoforged.fml.ModList;

@EmiEntrypoint
public class StaEmiPlugin implements EmiPlugin {

    public static final EmiRecipeCategory CENTRIFUGE = new EmiRecipeCategory(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "centrifuge"),
            EmiStack.of(SplittheAtom.BASIC_CENTRIFUGE.get()));

    public static final EmiRecipeCategory MYSTERY_CONVERSION = new EmiRecipeCategory(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "mystery_conversion"),
            EmiStack.of(SplittheAtom.MUSIC_DISC_GEIGER.get()));

    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(CENTRIFUGE);
        registry.addWorkstation(CENTRIFUGE, EmiStack.of(SplittheAtom.BASIC_CENTRIFUGE.get()));
        CentrifugeRecipe.all().forEach(recipe -> registry.addRecipe(new CentrifugeEmiRecipe(recipe)));
        if (!ModList.get().isLoaded("jei")) {
            registry.addCategory(MYSTERY_CONVERSION);
            registry.addRecipe(new GeigerDiscEmiRecipe());
        }
    }
}
