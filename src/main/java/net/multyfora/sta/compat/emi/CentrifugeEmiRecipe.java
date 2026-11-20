package net.multyfora.sta.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;

import net.multyfora.sta.compat.CentrifugeRecipe;
import net.multyfora.sta.compat.CentrifugeView;

import net.minecraft.network.chat.Component;

public class CentrifugeEmiRecipe extends BasicEmiRecipe {

    private final EmiStack product;
    private final EmiStack waste;

    public CentrifugeEmiRecipe(CentrifugeRecipe recipe) {
        super(StaEmiPlugin.CENTRIFUGE, recipe.id(), CentrifugeView.WIDTH, CentrifugeView.HEIGHT);
        recipe.inputs().forEach(stack -> inputs.add(EmiStack.of(stack)));
        product = EmiStack.of(recipe.product());
        waste = EmiStack.of(CentrifugeRecipe.waste());
        outputs.add(product);
        outputs.add(waste);
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        for (int i = 0; i < inputs.size(); i++) {
            widgets.addSlot(inputs.get(i), CentrifugeView.inputX(i, inputs.size()), CentrifugeView.INPUT_Y);
        }
        widgets.addTexture(EmiTexture.EMPTY_ARROW, CentrifugeView.ARROW_X, CentrifugeView.ARROW_Y);
        widgets.addDrawable(0, 0, CentrifugeView.WIDTH, CentrifugeView.HEIGHT,
                (graphics, mouseX, mouseY, delta) -> CentrifugeView.drawMachine(graphics));
        Component speed = CentrifugeRecipe.minSpeed();
        widgets.addText(speed, CentrifugeView.speedX(speed), CentrifugeView.SPEED_Y, CentrifugeView.TEXT_COLOR, false);
        widgets.addSlot(product, CentrifugeView.OUTPUT_X, CentrifugeView.PRODUCT_Y).recipeContext(this);
        widgets.addSlot(waste, CentrifugeView.OUTPUT_X, CentrifugeView.WASTE_Y).recipeContext(this)
                .appendTooltip(CentrifugeRecipe.wasteRange());
    }
}
