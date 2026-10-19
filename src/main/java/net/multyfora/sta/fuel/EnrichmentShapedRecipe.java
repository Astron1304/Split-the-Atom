package net.multyfora.sta.fuel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class EnrichmentShapedRecipe extends ShapedRecipe {

    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, SplittheAtom.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, Serializer> SERIALIZER =
            RECIPE_SERIALIZERS.register("enrichment_shaped", Serializer::new);

    private final ShapedRecipePattern recipePattern;
    private final ItemStack recipeResult;

    public EnrichmentShapedRecipe(String group, CraftingBookCategory category, ShapedRecipePattern pattern,
            ItemStack result, boolean showNotification) {
        super(group, category, pattern, result, showNotification);
        this.recipePattern = pattern;
        this.recipeResult = result;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        float total = 0.0F;
        int enriched = 0;
        for (ItemStack stack : input.items()) {
            if (Enrichment.has(stack)) {
                total += Enrichment.get(stack);
                enriched++;
            }
        }
        if (enriched > 0) {
            Enrichment.set(result, total / enriched);
        }
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }

    public static class Serializer implements RecipeSerializer<EnrichmentShapedRecipe> {

        private static final MapCodec<EnrichmentShapedRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(
                        Codec.STRING.optionalFieldOf("group", "").forGetter(ShapedRecipe::getGroup),
                        CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC)
                                .forGetter(ShapedRecipe::category),
                        ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.recipePattern),
                        ItemStack.STRICT_CODEC.fieldOf("result").forGetter(recipe -> recipe.recipeResult),
                        Codec.BOOL.optionalFieldOf("show_notification", true)
                                .forGetter(ShapedRecipe::showNotification))
                .apply(instance, EnrichmentShapedRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, EnrichmentShapedRecipe> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.STRING_UTF8, ShapedRecipe::getGroup,
                        CraftingBookCategory.STREAM_CODEC, ShapedRecipe::category,
                        ShapedRecipePattern.STREAM_CODEC, recipe -> recipe.recipePattern,
                        ItemStack.STREAM_CODEC, recipe -> recipe.recipeResult,
                        ByteBufCodecs.BOOL, ShapedRecipe::showNotification,
                        EnrichmentShapedRecipe::new);

        @Override
        public MapCodec<EnrichmentShapedRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, EnrichmentShapedRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
