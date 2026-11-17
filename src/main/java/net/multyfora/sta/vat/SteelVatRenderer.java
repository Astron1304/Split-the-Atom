package net.multyfora.sta.vat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.fluid.SmartFluidTank;

import net.createmod.catnip.render.FluidRenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

public class SteelVatRenderer extends SafeBlockEntityRenderer<SteelVatBlockEntity> {

    private static final float WALL_INSET = 1 / 128F;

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

        int radius = vat.getRadius();
        int bevel = vat.getBevel();
        int height = vat.getHeight();
        float fill = Math.min(1.0F, tank.getFluidAmount() / (float) tank.getCapacity());
        boolean gas = fluid.getFluidType().isLighterThanAir();
        float surface = gas ? height - fill * (height - 1) : 1.0F + fill * (height - 1);
        Direction facing = gas ? Direction.DOWN : Direction.UP;

        IClientFluidTypeExtensions client = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(client.getStillTexture(fluid));
        int color = client.getTintColor(fluid);
        int surfaceLight = LevelRenderer.getLightColor(vat.getLevel(),
                vat.getBlockPos().above(Mth.clamp((int) surface, 1, height - 1)));
        int luminosity = Math.max((surfaceLight >> 4) & 0xF, fluid.getFluidType().getLightLevel(fluid));
        surfaceLight = (surfaceLight & 0xF00000) | luminosity << 4;

        VertexConsumer builder = FluidRenderHelper.getFluidBuilder(buffer);
        for (int dz = -radius; dz <= radius; dz++) {
            int reach = Math.min(radius, 2 * radius - bevel - Math.abs(dz));
            FluidRenderHelper.renderStillTiledFace(facing, -reach, dz, reach + 1, dz + 1, surface, builder, ms,
                    surfaceLight, color, sprite);
        }

        float bottom = gas ? surface : 1.0F;
        float top = gas ? height : surface;
        if (top - bottom <= 0) {
            return;
        }
        for (int dz = -radius; dz <= radius; dz++) {
            int reach = Math.min(radius, 2 * radius - bevel - Math.abs(dz));
            FluidRenderHelper.renderStillTiledFace(Direction.WEST, dz, bottom, dz + 1, top, -reach + WALL_INSET,
                    builder, ms, surfaceLight, color, sprite);
            FluidRenderHelper.renderStillTiledFace(Direction.EAST, dz, bottom, dz + 1, top, reach + 1 - WALL_INSET,
                    builder, ms, surfaceLight, color, sprite);
        }
        for (int dx = -radius; dx <= radius; dx++) {
            int reach = Math.min(radius, 2 * radius - bevel - Math.abs(dx));
            FluidRenderHelper.renderStillTiledFace(Direction.NORTH, dx, bottom, dx + 1, top, -reach + WALL_INSET,
                    builder, ms, surfaceLight, color, sprite);
            FluidRenderHelper.renderStillTiledFace(Direction.SOUTH, dx, bottom, dx + 1, top, reach + 1 - WALL_INSET,
                    builder, ms, surfaceLight, color, sprite);
        }
    }
}
