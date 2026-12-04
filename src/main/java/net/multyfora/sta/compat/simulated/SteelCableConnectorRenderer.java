package net.multyfora.sta.compat.simulated;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.RopeStrandRenderer;

import net.createmod.catnip.render.CachedBuffers;
import net.multyfora.sta.cable.CableConnectorBlockEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SteelCableConnectorRenderer extends SafeBlockEntityRenderer<CableConnectorBlockEntity> {

    public SteelCableConnectorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRenderOffScreen(CableConnectorBlockEntity be) {
        return true;
    }

    @Override
    public boolean shouldRender(CableConnectorBlockEntity be, Vec3 cameraPos) {
        return true;
    }

    @Override
    protected void renderSafe(CableConnectorBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
            int light, int overlay) {
        RopeStrandHolderBehavior holder = SteelCableLinks.holder(be);
        if (holder == null) {
            return;
        }
        RopeStrandRenderer.render(be, holder, partialTicks, ms, buffer);
        if (!holder.isAttached() && !(be.isVirtual() && holder.renderAttached)) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        BlockState state = be.getBlockState();
        Vec3 offset = SteelCableLinks.attachment(pos, state).subtract(pos.getCenter());
        CachedBuffers.partialFacing(SteelCableClient.of(SteelCableLinks.kind(holder)).socket(), state,
                        be.facing().getOpposite())
                .translate(offset)
                .light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
    }
}
