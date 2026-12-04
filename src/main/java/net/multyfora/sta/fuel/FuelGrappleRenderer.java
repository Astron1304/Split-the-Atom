package net.multyfora.sta.fuel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

public class FuelGrappleRenderer implements BlockEntityRenderer<FuelGrappleBlockEntity> {

    public static final PartialModel FINGER = PartialModel
            .of(ResourceLocation.fromNamespaceAndPath("sta", "block/fuel_grapple_finger"));

    private static final float OPEN_DEGREES = 38.0F;
    private static final float PIVOT_X = 1.5F / 16.0F;
    private static final float PIVOT_Y = 4.5F / 16.0F;

    public FuelGrappleRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(FINGER.modelLocation()));
    }

    @Override
    public void render(FuelGrappleBlockEntity grapple, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = grapple.getBlockState();
        float open = grapple.open(partialTick);
        float eased = open * open * (3.0F - 2.0F * open);
        float swing = -OPEN_DEGREES * eased;
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.cutoutMipped());
        for (int side = 0; side < 4; side++) {
            CachedBuffers.partial(FINGER, state)
                    .center()
                    .rotateYDegrees(side * 90.0F)
                    .uncenter()
                    .translate(PIVOT_X, PIVOT_Y, 0.0F)
                    .rotateZDegrees(swing)
                    .translate(-PIVOT_X, -PIVOT_Y, 0.0F)
                    .light(packedLight)
                    .renderInto(poseStack, buffer);
        }
    }

    @Override
    public AABB getRenderBoundingBox(FuelGrappleBlockEntity grapple) {
        return new AABB(grapple.getBlockPos()).inflate(0.25D, 0.5D, 0.25D);
    }
}
