package net.multyfora.sta.generator;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class GeneratorRenderer extends KineticBlockEntityRenderer<GeneratorBlockEntity> {

    public GeneratorRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(GeneratorBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
            int light, int overlay) {
        if (VisualizationManager.supportsVisualization(be.getLevel())) {
            return;
        }
        BlockState state = be.getBlockState();
        if (!GeneratorBlock.isGenerator(state) || state.getValue(GeneratorBlock.CORE) == GeneratorCore.NONE) {
            return;
        }
        Direction.Axis axis = state.getValue(GeneratorBlock.HORIZONTAL_AXIS);
        Direction along = Direction.get(Direction.AxisDirection.POSITIVE, axis);
        Quaternionf facing = GeneratorPieces.facing(axis);
        float spin = getAngleForBe(be, be.getBlockPos(), axis);
        int lit = GeneratorPieces.light(be.getLevel(), be.getBlockPos(), state);
        VertexConsumer cutout = buffer.getBuffer(RenderType.cutoutMipped());
        for (GeneratorPieces.Piece piece : GeneratorPieces.of(state)) {
            SuperByteBuffer model = CachedBuffers.partial(piece.model(), state);
            model.light(lit);
            if (piece.spins()) {
                model.rotateCentered(spin, along);
            }
            model.rotateCentered(facing);
            piece.placement().apply(model);
            model.renderInto(ms, cutout);
        }
    }

    @Override
    public AABB getRenderBoundingBox(GeneratorBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(3.0D);
    }
}
