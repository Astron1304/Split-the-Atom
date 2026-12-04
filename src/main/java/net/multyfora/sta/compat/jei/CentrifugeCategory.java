package net.multyfora.sta.compat.jei;

import java.util.List;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.compat.CentrifugeRecipe;
import net.multyfora.sta.compat.CentrifugeView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public class CentrifugeCategory implements IRecipeCategory<CentrifugeRecipe> {

    public static final RecipeType<CentrifugeRecipe> TYPE =
            RecipeType.create(SplittheAtom.MODID, "centrifuge", CentrifugeRecipe.class);

    private final IDrawable icon;
    private final IDrawableStatic arrow;

    public CentrifugeCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(new ItemStack(SplittheAtom.BASIC_CENTRIFUGE.get()));
        arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public RecipeType<CentrifugeRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("sta.recipe.centrifuge");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return CentrifugeView.WIDTH;
    }

    @Override
    public int getHeight() {
        return CentrifugeView.HEIGHT;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, CentrifugeRecipe recipe, IFocusGroup focuses) {
        List<ItemStack> inputs = recipe.inputs();
        for (int i = 0; i < inputs.size(); i++) {
            builder.addSlot(RecipeIngredientRole.INPUT, CentrifugeView.inputX(i, inputs.size()) + 1,
                    CentrifugeView.INPUT_Y + 1)
                    .setStandardSlotBackground()
                    .addItemStack(inputs.get(i));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, CentrifugeView.OUTPUT_X + 1, CentrifugeView.PRODUCT_Y + 1)
                .setStandardSlotBackground()
                .addItemStack(recipe.product());
        builder.addSlot(RecipeIngredientRole.OUTPUT, CentrifugeView.OUTPUT_X + 1, CentrifugeView.WASTE_Y + 1)
                .setStandardSlotBackground()
                .addItemStack(CentrifugeRecipe.waste())
                .addRichTooltipCallback((view, tooltip) -> tooltip.add(CentrifugeRecipe.wasteRange()));
    }

    @Override
    public void draw(CentrifugeRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics graphics, double mouseX,
            double mouseY) {
        arrow.draw(graphics, CentrifugeView.ARROW_X, CentrifugeView.ARROW_Y);
        CentrifugeView.drawMachine(graphics);
        Component speed = CentrifugeRecipe.minSpeed();
        graphics.drawString(Minecraft.getInstance().font, speed, CentrifugeView.speedX(speed),
                CentrifugeView.SPEED_Y, CentrifugeView.TEXT_COLOR, false);
    }

    @Override
    public ResourceLocation getRegistryName(CentrifugeRecipe recipe) {
        return recipe.id();
    }
}
