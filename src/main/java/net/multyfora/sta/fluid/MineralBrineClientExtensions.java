package net.multyfora.sta.fluid;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

public class MineralBrineClientExtensions implements IClientFluidTypeExtensions {

    private static final ResourceLocation UNDERWATER = ResourceLocation.withDefaultNamespace("textures/misc/underwater.png");

    @SuppressWarnings("deprecation")
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(StaFluids.MINERAL_BRINE.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(StaFluids.FLOWING_MINERAL_BRINE.get(), RenderType.translucent());
        });
    }

    @Override
    public int getTintColor() {
        return StaFluids.MINERAL_BRINE_TINT;
    }

    @Override
    public ResourceLocation getStillTexture() {
        return StaFluids.MINERAL_BRINE_STILL;
    }

    @Override
    public ResourceLocation getFlowingTexture() {
        return StaFluids.MINERAL_BRINE_FLOW;
    }

    @Override
    public ResourceLocation getOverlayTexture() {
        return StaFluids.MINERAL_BRINE_FLOW;
    }

    @Override
    public ResourceLocation getRenderOverlayTexture(Minecraft mc) {
        return UNDERWATER;
    }
}
