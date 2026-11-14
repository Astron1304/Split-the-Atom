package net.multyfora.sta.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.multyfora.sta.radiation.client.RadiationGlow;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

@Mixin(GuiGraphics.class)
public class GuiGraphicsMixin {

    private static final String RENDER_ITEM =
            "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V";

    @Inject(method = RENDER_ITEM, at = @At("HEAD"), remap = false)
    private void sta$radiationGlowBehind(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed,
            int guiOffset, CallbackInfo ci) {
        RadiationGlow.behind((GuiGraphics) (Object) this, stack, x, y);
    }

    @Inject(method = RENDER_ITEM, at = @At("RETURN"), remap = false)
    private void sta$radiationGlowFront(LivingEntity entity, Level level, ItemStack stack, int x, int y, int seed,
            int guiOffset, CallbackInfo ci) {
        RadiationGlow.front((GuiGraphics) (Object) this, stack, x, y);
    }
}
