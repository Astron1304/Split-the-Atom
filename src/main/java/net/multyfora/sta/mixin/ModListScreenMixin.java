package net.multyfora.sta.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaModLogo;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.gui.ModListScreen;
import net.neoforged.neoforge.client.gui.widget.ModListWidget;

@Mixin(ModListScreen.class)
public class ModListScreenMixin {

    @Shadow(remap = false)
    private ModListWidget.ModEntry selected;

    @ModifyArg(method = "updateCache", remap = false, require = 0,
            at = @At(value = "INVOKE", remap = false,
                    target = "Lnet/neoforged/neoforge/client/gui/ModListScreen$InfoPanel;setInfo(Ljava/util/List;Lnet/minecraft/resources/ResourceLocation;Lnet/neoforged/neoforge/common/util/Size2i;)V"),
            index = 1)
    private ResourceLocation sta$animatedLogo(ResourceLocation logo) {
        if (logo == null || selected == null || !SplittheAtom.MODID.equals(selected.getInfo().getModId())) {
            return logo;
        }
        ResourceLocation animated = StaModLogo.texture();
        return animated == null ? logo : animated;
    }

    @Inject(method = "render", at = @At("HEAD"), remap = false, require = 0)
    private void sta$tickLogo(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (selected != null && SplittheAtom.MODID.equals(selected.getInfo().getModId())) {
            StaModLogo.tick();
        }
    }
}
