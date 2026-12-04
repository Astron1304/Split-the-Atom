package net.multyfora.sta.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.centrifuge.CentrifugeTuning;
import net.multyfora.sta.fuel.Enrichment;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public record CentrifugeRecipe(ResourceLocation id, List<ItemStack> inputs, ItemStack product) {

    public static List<CentrifugeRecipe> all() {
        List<CentrifugeRecipe> recipes = new ArrayList<>();
        ItemStack first = hexafluoride(CentrifugeTuning.firstPass());
        recipes.add(new CentrifugeRecipe(id("conversion"),
                List.of(new ItemStack(SplittheAtom.YELLOWCAKE.get()), new ItemStack(SplittheAtom.FLUORIDE.get())),
                first));
        ItemStack feed = first;
        int stage = 1;
        while (Enrichment.get(feed) < CentrifugeTuning.MAX_ENRICHMENT) {
            ItemStack product = hexafluoride(CentrifugeTuning.enrich(Enrichment.get(feed)));
            recipes.add(new CentrifugeRecipe(id("enrichment_" + stage++),
                    List.of(feed.copyWithCount(CentrifugeTuning.FEED_PER_PASS)), product));
            feed = product;
        }
        return recipes;
    }

    public static ItemStack waste() {
        return new ItemStack(SplittheAtom.NUCLEAR_WASTE.get(), CentrifugeTuning.MAX_WASTE);
    }

    public static Component wasteRange() {
        return Component.translatable("sta.recipe.centrifuge.waste", CentrifugeTuning.MIN_WASTE,
                CentrifugeTuning.MAX_WASTE);
    }

    public static Component minSpeed() {
        return Component.translatable("sta.recipe.centrifuge.min_speed",
                String.format(Locale.ROOT, "%.0f", CentrifugeTuning.MIN_SPEED));
    }

    private static ItemStack hexafluoride(float enrichment) {
        ItemStack stack = new ItemStack(SplittheAtom.URANIUM_HEXAFLUORIDE.get());
        Enrichment.set(stack, enrichment);
        return stack;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "/centrifuge/" + path);
    }
}
