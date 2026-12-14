package net.multyfora.sta.mixin;

import java.util.function.Function;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.multyfora.sta.model.SharedMultiPartModel;

import net.minecraft.client.renderer.block.model.multipart.MultiPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

@Mixin(value = MultiPart.class, remap = false)
public abstract class MultiPartBakeMixin {

    @Shadow
    @Final
    private StateDefinition<Block, BlockState> definition;

    @Unique
    private ModelState sta$bakedState;

    @Unique
    private BakedModel sta$baked;

    @Inject(method = "bake", at = @At("HEAD"), cancellable = true)
    private void sta$reuseBake(ModelBaker baker, Function<Material, TextureAtlasSprite> spriteGetter, ModelState state,
            CallbackInfoReturnable<BakedModel> cir) {
        if (sta$baked != null && sta$bakedState == state) {
            cir.setReturnValue(sta$baked);
        }
    }

    @Inject(method = "bake", at = @At("RETURN"), cancellable = true)
    private void sta$shareBake(ModelBaker baker, Function<Material, TextureAtlasSprite> spriteGetter, ModelState state,
            CallbackInfoReturnable<BakedModel> cir) {
        BakedModel model = cir.getReturnValue();
        if (model == null || model.getClass() != MultiPartBakedModel.class
                || !SharedMultiPartModel.shares(definition.getOwner())) {
            return;
        }
        model = new SharedMultiPartModel(((MultiPartBakedModelAccessor) model).sta$selectors());
        sta$bakedState = state;
        sta$baked = model;
        cir.setReturnValue(model);
    }
}
