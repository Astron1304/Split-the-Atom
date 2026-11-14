package net.multyfora.sta.radiation.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaClientConfig;
import net.multyfora.sta.radiation.Contamination;
import net.multyfora.sta.radiation.Irradiation;
import net.multyfora.sta.radiation.RadiationSources;
import net.multyfora.sta.radiation.RadiationType;
import net.multyfora.sta.radiation.SourceSpec;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public final class RadiationGlow {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "textures/gui/radiation_glow.png");
    private static final float HALO_SIZE = 24.0F;
    private static final float HALO_Z = 0.0F;
    private static final float MOTE_Z = 190.0F;
    private static final double PULSE_MILLIS = 3200.0D;
    private static final double CONTAMINATION_GRAY = 0.002D;
    private static final double FAINTEST_GRAY = 1.0E-6D;
    private static final double DECADES = 4.0D;
    private static final int MAX_MOTES = 3;

    private RadiationGlow() {
    }

    public static void behind(GuiGraphics graphics, ItemStack stack, int x, int y) {
        float strength = strength(stack);
        if (strength <= 0.0F) {
            return;
        }
        double phase = Util.getMillis() / PULSE_MILLIS * Mth.TWO_PI - x * 0.045D - y * 0.07D;
        float pulse = 0.8F + 0.2F * (float) Math.sin(phase);
        float alpha = (0.18F + 0.4F * strength) * pulse;
        int color = tint(stack);
        float half = HALO_SIZE / 2.0F;
        graphics.flush();
        Matrix4f matrix = graphics.pose().last().pose();
        BufferBuilder buffer = begin();
        quad(buffer, matrix, x + 8 - half, y + 8 - half, HALO_SIZE, HALO_SIZE, HALO_Z, 0.0F, 1.0F, color, alpha);
        end(buffer);
    }

    public static void front(GuiGraphics graphics, ItemStack stack, int x, int y) {
        float strength = strength(stack);
        int motes = Mth.clamp(Mth.ceil((strength - 0.5F) * 6.0F), 0, MAX_MOTES);
        if (motes <= 0) {
            return;
        }
        long millis = Util.getMillis();
        int color = tint(stack);
        graphics.flush();
        Matrix4f matrix = graphics.pose().last().pose();
        BufferBuilder buffer = begin();
        for (int i = 0; i < motes; i++) {
            int seed = Mth.murmurHash3Mixer(x * 31 + y * 17 + i * 101);
            long period = 2400L + (seed & 0x7FF);
            long clock = millis + (seed >>> 12 & 0xFFF);
            float life = (clock % period) / (float) period;
            int cycle = Mth.murmurHash3Mixer(seed + (int) (clock / period));
            float start = (cycle & 0xFF) / 255.0F;
            float px = x + 2.5F + start * 11.0F + Mth.sin(life * 5.0F + start * Mth.TWO_PI) * 0.8F;
            float py = y + 13.0F - life * 10.0F;
            float alpha = Mth.sin(life * Mth.PI) * (0.55F + 0.35F * strength);
            quad(buffer, matrix, px, py, 1.0F, 1.0F, MOTE_Z, 0.5F, 0.5F, color, alpha);
            quad(buffer, matrix, px - 1.0F, py, 3.0F, 1.0F, MOTE_Z, 0.5F, 0.5F, color, alpha * 0.3F);
            quad(buffer, matrix, px, py - 1.0F, 1.0F, 3.0F, MOTE_Z, 0.5F, 0.5F, color, alpha * 0.3F);
        }
        end(buffer);
    }

    static float strength(ItemStack stack) {
        if (stack.isEmpty() || !StaClientConfig.radiationItemGlow()) {
            return 0.0F;
        }
        double rate = 0.0D;
        SourceSpec spec = RadiationSources.item(stack.getItem());
        if (spec != null) {
            rate = spec.intensity();
        }
        Irradiation irradiation = stack.get(Irradiation.COMPONENT.get());
        if (irradiation != null) {
            ClientLevel level = Minecraft.getInstance().level;
            if (level != null) {
                rate += irradiation.grayPerHour(level.getGameTime());
            }
        }
        rate += Contamination.get(stack) * CONTAMINATION_GRAY;
        if (rate < FAINTEST_GRAY * 0.5D) {
            return 0.0F;
        }
        double decades = Math.log10(rate / FAINTEST_GRAY) / DECADES;
        return 0.4F + 0.6F * (float) Mth.clamp(decades, 0.0D, 1.0D);
    }

    static int tint(ItemStack stack) {
        SourceSpec spec = RadiationSources.item(stack.getItem());
        RadiationType type = spec == null ? RadiationType.GAMMA : spec.type();
        return switch (type) {
            case NEUTRON -> 0x4DFFC0;
            case BETA, ALPHA -> 0xB4FF4A;
            case GAMMA -> 0x6CFF52;
        };
    }

    static BufferBuilder begin() {
        RenderSystem.setShaderTexture(0, TEXTURE);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.depthMask(false);
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    static void end(BufferBuilder buffer) {
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    static void quad(BufferBuilder buffer, Matrix4f matrix, float x, float y, float width, float height,
            float z, float uv0, float uv1, int color, float alpha) {
        float r = (color >> 16 & 0xFF) / 255.0F;
        float g = (color >> 8 & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        float a = Mth.clamp(alpha, 0.0F, 1.0F);
        buffer.addVertex(matrix, x, y, z).setUv(uv0, uv0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x, y + height, z).setUv(uv0, uv1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x + width, y + height, z).setUv(uv1, uv1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x + width, y, z).setUv(uv1, uv0).setColor(r, g, b, a);
    }
}
