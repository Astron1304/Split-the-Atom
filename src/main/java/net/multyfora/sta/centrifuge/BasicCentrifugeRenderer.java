package net.multyfora.sta.centrifuge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.items.IItemHandler;

public class BasicCentrifugeRenderer implements BlockEntityRenderer<BasicCentrifugeBlockEntity> {

    public static final ModelResourceLocation BASIN_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath("sta", "block/basic_centrifuge_basin"));
    public static final ModelResourceLocation COG_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath("sta", "block/basic_centrifuge_cog"));
    public static final ModelResourceLocation LID_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath("sta", "block/basic_centrifuge_lid"));

    private static final float OPEN_ANGLE = 110.0F;
    private static final double HINGE_X = 0.5D;
    private static final double HINGE_Y = 15.0D / 16.0D;
    private static final double HINGE_Z = 15.1D / 16.0D;

    private static final float ITEM_SCALE = 0.12F;
    private static final double WALL_RADIUS = 4.1D / 16.0D;
    private static final double ITEM_Y = 11.2D / 16.0D;

    public BasicCentrifugeRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(BasicCentrifugeBlockEntity blockEntity, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockState state = blockEntity.getBlockState();
        RandomSource random = RandomSource.create(42L);
        RenderType renderType = RenderType.cutoutMipped();

        float cogAngle = KineticBlockEntityRenderer.getAngleForBe(blockEntity, blockEntity.getBlockPos(),
                Direction.Axis.Y);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(Axis.YP.rotation(cogAngle));
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        renderModel(minecraft, COG_MODEL, state, poseStack, bufferSource, renderType, random, packedLight,
                packedOverlay);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.getValue(BasicCentrifugeBlock.FACING).toYRot()));
        poseStack.translate(-0.5D, -0.5D, -0.5D);

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(blockEntity.renderAngle(partialTick)));
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        renderModel(minecraft, BASIN_MODEL, state, poseStack, bufferSource, renderType, random, packedLight,
                packedOverlay);
        renderContents(minecraft, blockEntity, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();

        float lidAngle = OPEN_ANGLE * blockEntity.lidProgress(partialTick);
        poseStack.pushPose();
        poseStack.translate(HINGE_X, HINGE_Y, HINGE_Z);
        poseStack.mulPose(Axis.XP.rotationDegrees(lidAngle));
        poseStack.translate(-HINGE_X, -HINGE_Y, -HINGE_Z);
        renderModel(minecraft, LID_MODEL, state, poseStack, bufferSource, renderType, random, packedLight,
                packedOverlay);
        poseStack.popPose();
        poseStack.popPose();
    }

    private void renderContents(Minecraft minecraft, BasicCentrifugeBlockEntity blockEntity, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        List<ItemStack> contents = new ArrayList<>();
        IItemHandler inventory = blockEntity.inventory();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                contents.add(stack);
            }
        }
        if (contents.size() == 1) {
            contents.add(contents.get(0));
        }
        for (int i = 0; i < contents.size(); i++) {
            float angle = 360.0F * i / contents.size();
            poseStack.pushPose();
            poseStack.translate(0.5D, ITEM_Y, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(-angle));
            poseStack.translate(0.0D, 0.0D, -WALL_RADIUS);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            minecraft.getItemRenderer().renderStatic(contents.get(i), ItemDisplayContext.FIXED, packedLight,
                    packedOverlay, poseStack, bufferSource, blockEntity.getLevel(), i);
            poseStack.popPose();
        }
    }

    private void renderModel(Minecraft minecraft, ModelResourceLocation location, BlockState state, PoseStack poseStack,
            MultiBufferSource bufferSource, RenderType renderType, RandomSource random, int packedLight,
            int packedOverlay) {
        BakedModel model = minecraft.getModelManager().getModel(location);
        var vertexConsumer = bufferSource.getBuffer(renderType);
        PoseStack.Pose pose = poseStack.last();
        for (Direction direction : Direction.values()) {
            for (BakedQuad quad : model.getQuads(state, direction, random, ModelData.EMPTY, renderType)) {
                vertexConsumer.putBulkData(pose, quad, 1.0F, 1.0F, 1.0F, 1.0F, packedLight, packedOverlay);
            }
        }
        for (BakedQuad quad : model.getQuads(state, null, random, ModelData.EMPTY, renderType)) {
            vertexConsumer.putBulkData(pose, quad, 1.0F, 1.0F, 1.0F, 1.0F, packedLight, packedOverlay);
        }
    }
}
