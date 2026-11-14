package net.multyfora.sta.turbine;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class TurbineRenderer {

    private TurbineRenderer() {
    }

    static void draw(BlockEntity be, float spinRadians, PoseStack ms, MultiBufferSource buffer, int light) {
        BlockState state = be.getBlockState();
        Direction flow = state.getValue(TurbinePartBlock.FACING);
        Quaternionf facing = TurbinePieces.facing(flow);
        Direction axis = Direction.get(Direction.AxisDirection.POSITIVE, flow.getAxis());
        VertexConsumer cutout = buffer.getBuffer(RenderType.cutoutMipped());
        for (TurbinePieces.Piece piece : TurbinePieces.of(be.getLevel(), be.getBlockPos(), state)) {
            SuperByteBuffer model = CachedBuffers.partial(piece.model(), state);
            model.light(light);
            if (piece.spins()) {
                model.rotateCentered(spinRadians, axis);
            }
            model.rotateCentered(facing);
            piece.placement().apply(model);
            model.renderInto(ms, cutout);
        }
    }

    static AABB bounds(BlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(TurbinePart.LP_ROTOR.bladeRadius() + 1);
    }

    public static class Kinetic<T extends KineticBlockEntity> extends KineticBlockEntityRenderer<T> {

        public Kinetic(BlockEntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected void renderSafe(T be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                int overlay) {
            if (VisualizationManager.supportsVisualization(be.getLevel())) {
                return;
            }
            Direction.Axis axis = be.getBlockState().getValue(TurbinePartBlock.FACING).getAxis();
            draw(be, getAngleForBe(be, be.getBlockPos(), axis), ms, buffer, light);
        }

        @Override
        public AABB getRenderBoundingBox(T blockEntity) {
            return bounds(blockEntity);
        }
    }

    public static class Chest extends SafeBlockEntityRenderer<TurbineSteamChestBlockEntity> {

        public Chest(BlockEntityRendererProvider.Context context) {
        }

        @Override
        protected void renderSafe(TurbineSteamChestBlockEntity be, float partialTicks, PoseStack ms,
                MultiBufferSource buffer, int light, int overlay) {
            draw(be, 0.0F, ms, buffer, light);
        }

        @Override
        public AABB getRenderBoundingBox(TurbineSteamChestBlockEntity blockEntity) {
            return bounds(blockEntity);
        }
    }
}
