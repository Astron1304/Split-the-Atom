package net.multyfora.sta.siren;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

public class SirenRenderer extends SafeBlockEntityRenderer<SirenBlockEntity> {

    public static final PartialModel ROTOR = PartialModel
            .of(ResourceLocation.fromNamespaceAndPath("sta", "block/siren/rotor"));

    public SirenRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(SirenBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
            int light, int overlay) {
        CachedBuffers.partial(ROTOR, be.getBlockState())
                .rotateCentered(be.angle(partialTicks) * Mth.DEG_TO_RAD, Direction.UP)
                .light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }

    @Override
    public AABB getRenderBoundingBox(SirenBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.25D, 0.5D, 1.25D);
    }
}
