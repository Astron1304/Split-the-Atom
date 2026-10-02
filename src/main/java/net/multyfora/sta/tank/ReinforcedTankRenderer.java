package net.multyfora.sta.tank;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankRenderer;

import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.neoforge.fluids.FluidStack;

public class ReinforcedTankRenderer extends FluidTankRenderer {

    public ReinforcedTankRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(FluidTankBlockEntity blockEntity, float partialTicks, PoseStack ms,
            MultiBufferSource buffer, int light, int overlay) {
        if (!(blockEntity instanceof ReinforcedTankBlockEntity tank) || !tank.isController()) {
            return;
        }
        if (!tank.hasWindows()) {
            if (tank.boiler.isActive()) {
                renderAsBoiler(tank, partialTicks, ms, buffer, light, overlay);
            }
            return;
        }

        ReinforcedFluidTank inventory = tank.vesselInventory();
        if (inventory == null) {
            return;
        }

        TankColumn column = TankColumn.of(tank.getHeight(), inventory.getFluidAmount(),
                inventory.getSteamAmount(), inventory.getCapacity());
        if (column.isEmpty()) {
            return;
        }

        float hull = TankColumn.hullWidth();
        float xMin = hull;
        float xMax = xMin + tank.getWidth() - 2 * hull;
        float zMin = hull;
        float zMax = zMin + tank.getWidth() - 2 * hull;

        ms.pushPose();
        if (column.hasLiquid()) {
            render(inventory.getFluid(), xMin, column.liquidMin(), zMin, xMax, column.liquidMax(), zMax, buffer, ms,
                    light);
        }
        if (column.hasVapour()) {
            render(inventory.getSteam(), xMin, column.vapourMin(), zMin, xMax, column.vapourMax(), zMax, buffer, ms,
                    light);
        }
        ms.popPose();
    }

    private static void render(FluidStack stack, float xMin, float yMin, float zMin, float xMax, float yMax,
            float zMax, MultiBufferSource buffer, PoseStack ms, int light) {
        if (stack.isEmpty()) {
            return;
        }
        NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(stack, xMin, yMin, zMin, xMax, yMax, zMax, buffer, ms,
                light, false, true);
    }
}
