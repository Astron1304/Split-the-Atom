package net.multyfora.sta.instrument;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import org.joml.Matrix4f;

final class InstrumentDraw {

    static final int FULL_BRIGHT = 0xF000F0;

    private InstrumentDraw() {
    }

    static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath("sta", "block/instrument/" + name));
    }

    static int argb(int rgb, float alpha) {
        return (Math.round(alpha * 255.0F) & 0xFF) << 24 | rgb & 0xFFFFFF;
    }

    static int scale(int rgb, float factor) {
        int r = Math.min(255, Math.round((rgb >> 16 & 0xFF) * factor));
        int g = Math.min(255, Math.round((rgb >> 8 & 0xFF) * factor));
        int b = Math.min(255, Math.round((rgb & 0xFF) * factor));
        return r << 16 | g << 8 | b;
    }

    static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 0xFF) * (1 - t) + (b >> 16 & 0xFF) * t);
        int g = Math.round((a >> 8 & 0xFF) * (1 - t) + (b >> 8 & 0xFF) * t);
        int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return r << 16 | g << 8 | bl;
    }

    static void rect(PoseStack ms, MultiBufferSource buffers, float x0, float y0, float x1, float y1, float z, int argb,
            int light) {
        VertexConsumer out = buffers.getBuffer(RenderType.textBackground());
        Matrix4f pose = ms.last().pose();
        out.addVertex(pose, x1, y0, z).setColor(argb).setLight(light);
        out.addVertex(pose, x0, y0, z).setColor(argb).setLight(light);
        out.addVertex(pose, x0, y1, z).setColor(argb).setLight(light);
        out.addVertex(pose, x1, y1, z).setColor(argb).setLight(light);
    }

    static void glow(PoseStack ms, MultiBufferSource buffers, float x0, float y0, float x1, float y1, float z, int argb) {
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        Matrix4f pose = ms.last().pose();
        out.addVertex(pose, x1, y0, z).setColor(argb);
        out.addVertex(pose, x0, y0, z).setColor(argb);
        out.addVertex(pose, x0, y1, z).setColor(argb);
        out.addVertex(pose, x1, y1, z).setColor(argb);
    }

    static void glowBox(PoseStack ms, MultiBufferSource buffers, float x0, float y0, float z0, float x1, float y1,
            float z1, int argb) {
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        Matrix4f p = ms.last().pose();
        quad(out, p, argb, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        quad(out, p, argb, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(out, p, argb, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        quad(out, p, argb, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(out, p, argb, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        quad(out, p, argb, x1, y0, z1, x0, y0, z1, x0, y0, z0, x1, y0, z0);
    }

    private static void quad(VertexConsumer out, Matrix4f p, int argb, float... v) {
        for (int i = 0; i < 12; i += 3) {
            out.addVertex(p, v[i], v[i + 1], v[i + 2]).setColor(argb);
        }
    }

    static void spriteFront(PoseStack ms, MultiBufferSource buffers, TextureAtlasSprite sprite, float[] uv, float x0,
            float y0, float x1, float y1, float z, int argb, int light) {
        VertexConsumer out = buffers.getBuffer(RenderType.text(InventoryMenu.BLOCK_ATLAS));
        Matrix4f pose = ms.last().pose();
        float u0 = sprite.getU(uv[0] / 16.0F), u1 = sprite.getU(uv[2] / 16.0F);
        float v0 = sprite.getV(uv[1] / 16.0F), v1 = sprite.getV(uv[3] / 16.0F);
        out.addVertex(pose, x1, y0, z).setColor(argb).setUv(u0, v1).setLight(light);
        out.addVertex(pose, x0, y0, z).setColor(argb).setUv(u1, v1).setLight(light);
        out.addVertex(pose, x0, y1, z).setColor(argb).setUv(u1, v0).setLight(light);
        out.addVertex(pose, x1, y1, z).setColor(argb).setUv(u0, v0).setLight(light);
    }

    static void spriteBox(PoseStack ms, MultiBufferSource buffers, TextureAtlasSprite sprite, float[] front,
            float[] side, float x0, float y0, float z0, float x1, float y1, float z1, int argb, int light) {
        VertexConsumer out = buffers.getBuffer(RenderType.cutout());
        PoseStack.Pose pose = ms.last();
        float fu0 = sprite.getU(front[0] / 16.0F), fu1 = sprite.getU(front[2] / 16.0F);
        float fv0 = sprite.getV(front[1] / 16.0F), fv1 = sprite.getV(front[3] / 16.0F);
        vertex(out, pose, x1, y0, z0, fu0, fv1, argb, light, 0, 0, -1);
        vertex(out, pose, x0, y0, z0, fu1, fv1, argb, light, 0, 0, -1);
        vertex(out, pose, x0, y1, z0, fu1, fv0, argb, light, 0, 0, -1);
        vertex(out, pose, x1, y1, z0, fu0, fv0, argb, light, 0, 0, -1);
        float su0 = sprite.getU(side[0] / 16.0F), su1 = sprite.getU(side[2] / 16.0F);
        float sv0 = sprite.getV(side[1] / 16.0F), sv1 = sprite.getV(side[3] / 16.0F);
        vertex(out, pose, x1, y0, z1, su1, sv1, argb, light, 1, 0, 0);
        vertex(out, pose, x1, y0, z0, su0, sv1, argb, light, 1, 0, 0);
        vertex(out, pose, x1, y1, z0, su0, sv0, argb, light, 1, 0, 0);
        vertex(out, pose, x1, y1, z1, su1, sv0, argb, light, 1, 0, 0);
        vertex(out, pose, x0, y0, z0, su0, sv1, argb, light, -1, 0, 0);
        vertex(out, pose, x0, y0, z1, su1, sv1, argb, light, -1, 0, 0);
        vertex(out, pose, x0, y1, z1, su1, sv0, argb, light, -1, 0, 0);
        vertex(out, pose, x0, y1, z0, su0, sv0, argb, light, -1, 0, 0);
        vertex(out, pose, x0, y1, z1, su1, sv0, argb, light, 0, 1, 0);
        vertex(out, pose, x1, y1, z1, su1, sv1, argb, light, 0, 1, 0);
        vertex(out, pose, x1, y1, z0, su0, sv1, argb, light, 0, 1, 0);
        vertex(out, pose, x0, y1, z0, su0, sv0, argb, light, 0, 1, 0);
        vertex(out, pose, x1, y0, z1, su1, sv0, argb, light, 0, -1, 0);
        vertex(out, pose, x0, y0, z1, su1, sv1, argb, light, 0, -1, 0);
        vertex(out, pose, x0, y0, z0, su0, sv1, argb, light, 0, -1, 0);
        vertex(out, pose, x1, y0, z0, su0, sv0, argb, light, 0, -1, 0);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v,
            int argb, int light, float nx, float ny, float nz) {
        out.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setLight(light).setNormal(pose, nx, ny, nz);
    }

    static float width(Font font, String text, float scale) {
        return font.width(text) * scale;
    }

    static void text(PoseStack ms, MultiBufferSource buffers, Font font, String text, float left, float top, float z,
            float scale, int rgb, int light) {
        ms.pushPose();
        ms.translate(left, top, z);
        ms.scale(-scale, -scale, scale);
        font.drawInBatch(text, 0.0F, 0.0F, 0xFF000000 | rgb, false, ms.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        ms.popPose();
    }

    static void textRight(PoseStack ms, MultiBufferSource buffers, Font font, String text, float right, float top,
            float z, float scale, int rgb, int light) {
        text(ms, buffers, font, text, right + width(font, text, scale), top, z, scale, rgb, light);
    }

    static void textCentred(PoseStack ms, MultiBufferSource buffers, Font font, String text, float centre, float top,
            float z, float scale, int rgb, int light) {
        text(ms, buffers, font, text, centre + width(font, text, scale) / 2.0F, top, z, scale, rgb, light);
    }

    static float fit(Font font, String text, float scale, float room) {
        float w = width(font, text, scale);
        return w > room ? scale * room / w : scale;
    }
}
