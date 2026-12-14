package net.multyfora.sta.nuke;

import java.nio.ByteBuffer;

import javax.annotation.Nullable;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.client.renderer.ShaderInstance;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
final class NukeNoise {

    static final int SIZE = 128;
    private static final int LAYERS_PER_FRAME = 16;

    private static int texture;
    private static int pending;
    private static int nextLayer;
    @Nullable
    private static VertexBuffer quad;

    private NukeNoise() {
    }

    static int texture(@Nullable ShaderInstance shader) {
        build(shader, SIZE);
        return texture;
    }

    static void prewarm(@Nullable ShaderInstance shader) {
        build(shader, LAYERS_PER_FRAME);
    }

    private static void build(@Nullable ShaderInstance shader, int layers) {
        if (texture != 0 || shader == null) {
            return;
        }
        if (quad == null) {
            quad = NukeRenderer.buildScreenQuad();
        }
        if (pending == 0) {
            pending = GlStateManager._genTexture();
            nextLayer = 0;
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, pending);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_WRAP_R, GL11.GL_REPEAT);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL11.GL_RGBA8, SIZE, SIZE, SIZE, 0, GL11.GL_RGBA,
                    GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
        }

        int previousFramebuffer = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);

        int framebuffer = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        RenderSystem.viewport(0, 0, SIZE, SIZE);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> shader);
        quad.bind();
        int end = Math.min(SIZE, nextLayer + layers);
        for (; nextLayer < end; nextLayer++) {
            GL30.glFramebufferTextureLayer(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, pending, 0, nextLayer);
            shader.safeGetUniform("Layer").set((float) nextLayer);
            quad.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
        }
        VertexBuffer.unbind();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, previousFramebuffer);
        GlStateManager._glDeleteFramebuffers(framebuffer);
        RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        if (blend) {
            RenderSystem.enableBlend();
        }
        if (depthTest) {
            RenderSystem.enableDepthTest();
        }
        if (cull) {
            RenderSystem.enableCull();
        }
        RenderSystem.depthMask(depthMask);

        if (nextLayer >= SIZE) {
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, pending);
            GL30.glGenerateMipmap(GL12.GL_TEXTURE_3D);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
            texture = pending;
            pending = 0;
            SplittheAtom.LOGGER.debug("Generated the nuclear cloud noise on the GPU");
        }
    }

    static void release() {
        if (texture != 0) {
            GlStateManager._deleteTexture(texture);
            texture = 0;
        }
    }
}
