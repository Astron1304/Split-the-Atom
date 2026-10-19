package net.multyfora.sta.vat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.fluid.SmartFluidTank;

import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.fluids.FluidStack;

public class SteelVatRenderer extends SafeBlockEntityRenderer<SteelVatBlockEntity> {

    private static final float INSET = 1 / 128f;

    public SteelVatRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(SteelVatBlockEntity vat, float partialTicks, PoseStack ms, MultiBufferSource buffer,
            int light, int overlay) {
        if (!vat.isController() || vat.getLevel() == null) {
            return;
        }
        SmartFluidTank tank = vat.getTank();
        FluidStack fluid = tank.getFluid();
        if (fluid.isEmpty() || tank.getCapacity() <= 0) {
            return;
        }

        int width = vat.getWidth();
        int height = vat.getHeight();
        float fill = Math.min(1.0F, tank.getFluidAmount() / (float) tank.getCapacity());
        float yMin = 1.0F;
        float yMax = yMin + fill * (height - 1);
        float min = 1.0F + INSET;
        float max = width - 1.0F - INSET;

        int surfaceLight = LevelRenderer.getLightColor(vat.getLevel(),
                vat.getBlockPos().offset(width / 2, Mth.clamp((int) yMax, 1, height - 1), width / 2));
        NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(fluid, min, yMin, min, max, yMax, max, buffer, ms,
                surfaceLight, false, true);
    }
}
