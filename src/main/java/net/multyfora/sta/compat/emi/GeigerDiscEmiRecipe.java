package net.multyfora.sta.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;

import net.multyfora.sta.compat.GeigerDiscConversion;

import net.minecraft.resources.ResourceLocation;

public class GeigerDiscEmiRecipe extends BasicEmiRecipe {

    private static final ResourceLocation CREATE_WIDGETS =
            ResourceLocation.fromNamespaceAndPath("create", "textures/gui/jei/widgets.png");
    private static final EmiTexture LONG_ARROW = new EmiTexture(CREATE_WIDGETS, 19, 0, 71, 10);
    private static final EmiTexture QUESTION_MARK = new EmiTexture(CREATE_WIDGETS, 0, 178, 12, 16);

    public GeigerDiscEmiRecipe() {
        super(StaEmiPlugin.MYSTERY_CONVERSION, GeigerDiscConversion.ID, 134, 36);
        inputs.add(EmiIngredient.of(GeigerDiscConversion.inputs().stream().map(EmiStack::of).toList()));
        outputs.add(EmiStack.of(GeigerDiscConversion.output()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addSlot(inputs.get(0), 6, 13);
        widgets.addTexture(LONG_ARROW, 31, 17);
        widgets.addTexture(QUESTION_MARK, 60, 1);
        widgets.addSlot(outputs.get(0), 110, 13).recipeContext(this);
    }
}
