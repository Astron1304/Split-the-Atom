package net.multyfora.sta.fluid;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;

import org.joml.Vector3f;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

public class UraniumSolutionClientExtensions implements IClientFluidTypeExtensions {

    private static final ResourceLocation UNDERWATER = ResourceLocation.withDefaultNamespace("textures/misc/underwater.png");

    @SuppressWarnings("deprecation")
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(StaFluids.URANIUM_SOLUTION.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(StaFluids.FLOWING_URANIUM_SOLUTION.get(), RenderType.translucent());
        });
    }

    @Override
    public ResourceLocation getStillTexture() {
        return StaFluids.URANIUM_SOLUTION_STILL;
    }

    @Override
    public ResourceLocation getFlowingTexture() {
        return StaFluids.URANIUM_SOLUTION_FLOW;
    }

    @Override
    public ResourceLocation getOverlayTexture() {
        return StaFluids.URANIUM_SOLUTION_FLOW;
    }

    @Override
    public ResourceLocation getRenderOverlayTexture(Minecraft mc) {
        return UNDERWATER;
    }

    @Override
    public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance,
            float darkenWorldAmount, Vector3f fluidFogColor) {
        int c = StaFluids.URANIUM_SOLUTION_FOG;
        return new Vector3f(((c >> 16) & 0xFF) / 255.0F, ((c >> 8) & 0xFF) / 255.0F, (c & 0xFF) / 255.0F);
    }

    @Override
    public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick,
            float nearDistance, float farDistance, FogShape shape) {
        RenderSystem.setShaderFogStart(-1.0F);
        RenderSystem.setShaderFogEnd(5.0F);
        RenderSystem.setShaderFogShape(FogShape.SPHERE);
    }
}
