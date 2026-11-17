package net.multyfora.sta.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.multyfora.sta.fuel.Enrichment;

import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

@Mixin(value = FillingBySpout.class, remap = false)
public abstract class FillingBySpoutMixin {

    @WrapOperation(method = "fillItem", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/fluids/transfer/FillingRecipe;rollResults(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))
    private static List<ItemStack> sta$keepEnrichment(FillingRecipe recipe, RandomSource random,
            Operation<List<ItemStack>> original, @Local(argsOnly = true) ItemStack stack) {
        List<ItemStack> results = original.call(recipe, random);
        for (ItemStack result : results) {
            Enrichment.copy(stack, result);
        }
        return results;
    }
}
