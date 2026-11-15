package net.multyfora.sta.particle;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ElectricRenderTypes {

    public static final ParticleRenderType GLOW = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textureManager) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        }

        @Override
        public boolean isTranslucent() {
            return true;
        }

        @Override
        public String toString() {
            return "STA_ELECTRIC_GLOW";
        }
    };

    private ElectricRenderTypes() {
    }

    public static void ribbon(VertexConsumer buffer, Vec3 camera, Vec3 from, Vec3 to, float width, float r, float g,
            float b, float alpha) {
        Vec3 along = to.subtract(from);
        Vec3 middle = from.add(to).scale(0.5D);
        Vec3 side = along.cross(camera.subtract(middle));
        if (side.lengthSqr() < 1.0E-10D) {
            return;
        }
        side = side.normalize().scale(width * 0.5D);
        vertex(buffer, camera, from.subtract(side), r, g, b, alpha);
        vertex(buffer, camera, from.add(side), r, g, b, alpha);
        vertex(buffer, camera, to.add(side), r, g, b, alpha);
        vertex(buffer, camera, to.subtract(side), r, g, b, alpha);
    }

    private static void vertex(VertexConsumer buffer, Vec3 camera, Vec3 point, float r, float g, float b,
            float alpha) {
        buffer.addVertex((float) (point.x - camera.x), (float) (point.y - camera.y), (float) (point.z - camera.z))
                .setColor(r, g, b, alpha);
    }
}
