package net.multyfora.sta.tank;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankRenderer;

import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.createmod.catnip.render.FluidRenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.fluids.FluidStack;

public class ReinforcedTankRenderer extends FluidTankRenderer {

    private static final ResourceLocation TUBE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sta", "block/reinforced_pipes");
    private static final int TUBE_TINT = 0xFFE0A070;
    private static final float TUBE_RADIUS = 0.045F;
    private static final float TUBE_SPREAD = 0.3F;
    private static final float[] TUBE_ROWS = { 0.3F, 0.7F };
    private static final float TUBE_SHEET = 0.12F;
    private static final float TUBE_HEADROOM = 0.35F;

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
        if (tank.isSteamGenerator()) {
            renderTubeBundle(tank, ms, buffer, light);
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

    private static void renderTubeBundle(ReinforcedTankBlockEntity tank, PoseStack ms, MultiBufferSource buffer,
            int light) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(TUBE_TEXTURE);
        VertexConsumer builder = FluidRenderHelper.getFluidBuilder(buffer);
        float hull = TankColumn.hullWidth();
        int width = tank.getWidth();
        float sheet = hull + TUBE_SHEET;
        float bend = tank.getHeight() - hull - TUBE_HEADROOM;

        ms.pushPose();
        box(builder, ms, light, sprite, hull, hull, hull, width - hull, sheet, width - hull);
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                for (float row : TUBE_ROWS) {
                    float zc = z + row;
                    float near = x + 0.5F - TUBE_SPREAD;
                    float far = x + 0.5F + TUBE_SPREAD;
                    box(builder, ms, light, sprite, near - TUBE_RADIUS, sheet, zc - TUBE_RADIUS,
                            near + TUBE_RADIUS, bend, zc + TUBE_RADIUS);
                    box(builder, ms, light, sprite, far - TUBE_RADIUS, sheet, zc - TUBE_RADIUS,
                            far + TUBE_RADIUS, bend, zc + TUBE_RADIUS);
                    box(builder, ms, light, sprite, near - TUBE_RADIUS, bend, zc - TUBE_RADIUS,
                            far + TUBE_RADIUS, bend + 2 * TUBE_RADIUS, zc + TUBE_RADIUS);
                }
            }
        }
        ms.popPose();
    }

    private static void box(VertexConsumer builder, PoseStack ms, int light, TextureAtlasSprite sprite, float x0,
            float y0, float z0, float x1, float y1, float z1) {
        FluidRenderHelper.renderStillTiledFace(Direction.DOWN, x0, z0, x1, z1, y0, builder, ms, light, TUBE_TINT,
                sprite);
        FluidRenderHelper.renderStillTiledFace(Direction.UP, x0, z0, x1, z1, y1, builder, ms, light, TUBE_TINT,
                sprite);
        FluidRenderHelper.renderStillTiledFace(Direction.NORTH, x0, y0, x1, y1, z0, builder, ms, light, TUBE_TINT,
                sprite);
        FluidRenderHelper.renderStillTiledFace(Direction.SOUTH, x0, y0, x1, y1, z1, builder, ms, light, TUBE_TINT,
                sprite);
        FluidRenderHelper.renderStillTiledFace(Direction.WEST, z0, y0, z1, y1, x0, builder, ms, light, TUBE_TINT,
                sprite);
        FluidRenderHelper.renderStillTiledFace(Direction.EAST, z0, y0, z1, y1, x1, builder, ms, light, TUBE_TINT,
                sprite);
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
