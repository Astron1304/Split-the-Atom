package net.multyfora.sta.pump;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;

public class IndustrialPumpRenderer extends KineticBlockEntityRenderer<IndustrialPumpBlockEntity> {

    public static final PartialModel COG = PartialModel
            .of(ResourceLocation.fromNamespaceAndPath("sta", "block/industrial_cog"));

    public IndustrialPumpRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(COG.modelLocation()));
    }

    @Override
    protected void renderSafe(IndustrialPumpBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        RenderType type = getRenderType(be, state);

        SuperByteBuffer cog = CachedBuffers.partialFacing(COG, state);
        renderRotatingBuffer(be, cog, ms, buffer.getBuffer(type), light);

        FilteringRenderer.renderOnBlockEntity(be, partialTicks, ms, buffer, light, overlay);
    }
}
