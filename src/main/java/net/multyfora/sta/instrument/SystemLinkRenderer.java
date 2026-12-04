package net.multyfora.sta.instrument;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

public class SystemLinkRenderer implements BlockEntityRenderer<SystemLinkBlockEntity> {

    private static final int IDLE = 0x5BEA4E;
    private static final int PULSE_TICKS = 8;

    public SystemLinkRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(SystemLinkBlockEntity link, float partialTick, PoseStack ms, MultiBufferSource buffers,
            int light, int overlay) {
        if (link.getLevel() == null) {
            return;
        }
        Direction facing = link.getBlockState().getValue(SystemLinkBlock.FACING);
        float now = link.getLevel().getGameTime() + partialTick;
        SystemReading reading = link.reading();
        int rgb = IDLE;
        float strength = 0.45F;
        if (reading == null) {
            rgb = Alarm.Lamp.RED.color();
            strength = Mth.frac(now / 40.0F) < 0.5F ? 0.5F : 0.15F;
        } else {
            Alarm worst = reading.worst();
            if (worst != null && worst.lamp().fault()) {
                rgb = worst.lamp().color();
            }
        }
        float since = now - link.receivedAt();
        if (since >= 0.0F && since < PULSE_TICKS) {
            strength += 0.55F * (1.0F - since / PULSE_TICKS);
        }
        ms.pushPose();
        ms.translate(0.5D, 0.5D, 0.5D);
        switch (facing) {
            case DOWN -> ms.mulPose(Axis.XP.rotationDegrees(180.0F));
            case UP -> {
            }
            default -> {
                ms.mulPose(Axis.YP.rotationDegrees(180.0F - facing.toYRot()));
                ms.mulPose(Axis.XP.rotationDegrees(-90.0F));
            }
        }
        ms.translate(-0.5D, -0.5D, -0.5D);
        ms.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        InstrumentDraw.glowBox(ms, buffers, 7.0F, 6.0F, 7.0F, 9.0F, 8.0F, 9.0F,
                InstrumentDraw.argb(rgb, Math.min(1.0F, strength)));
        InstrumentDraw.glowBox(ms, buffers, 6.4F, 6.0F, 6.4F, 9.6F, 8.8F, 9.6F,
                InstrumentDraw.argb(rgb, Math.min(1.0F, strength) * 0.3F));
        ms.popPose();
    }
}
