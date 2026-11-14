package net.multyfora.sta.bomb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import org.joml.Matrix4f;

import net.neoforged.neoforge.client.event.ModelEvent;

public class NuclearBombRenderer implements BlockEntityRenderer<NuclearBombBlockEntity> {

    public static final PartialModel NEEDLE_MEDIUM = PartialModel
            .of(ResourceLocation.fromNamespaceAndPath("sta", "block/nuclear_bomb/needle_medium"));
    public static final PartialModel NEEDLE_LARGE = PartialModel
            .of(ResourceLocation.fromNamespaceAndPath("sta", "block/nuclear_bomb/needle_large"));

    private static final float PIXEL = 1.0F / 16.0F;
    private static final float NEEDLE_REST = -118.0F;
    private static final float NEEDLE_SWEEP = 236.0F;
    private static final float NEEDLE_SNAP = 0.18F;
    private static final float NEEDLE_OVERSHOOT = 0.22F;
    private static final float LAMP_FLASHES = 26.0F;

    public NuclearBombRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(NEEDLE_MEDIUM.modelLocation()));
        event.register(ModelResourceLocation.standalone(NEEDLE_LARGE.modelLocation()));
    }

    @Override
    public void render(NuclearBombBlockEntity bomb, float partialTick, PoseStack ms, MultiBufferSource buffers,
            int light, int overlay) {
        NuclearBombTier tier = bomb.tier();
        BlockState state = bomb.getBlockState();
        float progress = bomb.fuseProgress(partialTick);
        float spin = progress * progress;

        ms.pushPose();
        ms.translate(0.5D, 0.5D, 0.5D);
        ms.mulPose(Axis.YP.rotationDegrees(180.0F - bomb.facing().toYRot()));
        ms.scale(PIXEL, PIXEL, PIXEL);

        VertexConsumer solid = buffers.getBuffer(RenderType.cutoutMipped());
        for (float[] g : NuclearBombFittings.gauges(tier)) {
            ms.pushPose();
            ms.translate(g[0], g[1], g[2]);
            ms.mulPose(Axis.ZP.rotationDegrees(NEEDLE_REST + NEEDLE_SWEEP * ticked(progress, tier)));
            ms.scale(16.0F, 16.0F, 16.0F);
            ms.translate(-0.5D, -0.5D, -0.5D);
            CachedBuffers.partial(tier == NuclearBombTier.LARGE ? NEEDLE_LARGE : NEEDLE_MEDIUM, state).light(light)
                    .renderInto(ms, solid);
            ms.popPose();
        }
        if (progress > 0.0F) {
            VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
            Matrix4f pose = ms.last().pose();
            float flash = 0.5F + 0.5F * Mth.sin(LAMP_FLASHES * Mth.TWO_PI * spin);
            float lamp = 0.25F + 0.75F * flash;
            for (float[] b : NuclearBombFittings.lamps(tier)) {
                box(glow, pose, b, 1.0F, 0.27F, 0.45F, lamp);
            }
            for (float[] b : NuclearBombFittings.arms(tier)) {
                arm(glow, pose, b, 1.0F, 0.27F, 0.45F, lamp);
            }
            float surge = 0.15F + 0.75F * progress * progress;
            for (float[] b : NuclearBombFittings.windows(tier)) {
                box(glow, pose, b, 0.45F, 1.0F, 0.5F, surge * (0.75F + 0.25F * flash));
            }
        }
        ms.popPose();
    }

    private static float ticked(float progress, NuclearBombTier tier) {
        float seconds = tier.fuseTicks() / 20.0F;
        float elapsed = progress * seconds;
        float whole = Mth.floor(elapsed);
        float t = Math.min((elapsed - whole) / NEEDLE_SNAP, 1.0F);
        float step = t * t * (3.0F - 2.0F * t) + NEEDLE_OVERSHOOT * Mth.sin(Mth.PI * t);
        return Math.min((whole + step) / seconds, 1.0F);
    }

    private static void box(VertexConsumer out, Matrix4f pose, float[] b, float red, float green, float blue, float alpha) {
        float x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
        if (z1 > z0) {
            quad(out, pose, red, green, blue, alpha, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
            quad(out, pose, red, green, blue, alpha, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1);
        } else {
            quad(out, pose, red, green, blue, alpha, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
            quad(out, pose, red, green, blue, alpha, x1, y0, z0, x1, y1, z0, x0, y1, z0, x0, y0, z0);
        }
        if (x1 > x0 && y1 > y0 && z1 > z0) {
            quad(out, pose, red, green, blue, alpha, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0);
            quad(out, pose, red, green, blue, alpha, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
            quad(out, pose, red, green, blue, alpha, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        }
    }

    private static void arm(VertexConsumer out, Matrix4f pose, float[] b, float red, float green, float blue, float alpha) {
        float x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
        if (x1 - x0 > z1 - z0) {
            quad(out, pose, red, green, blue, alpha, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
            quad(out, pose, red, green, blue, alpha, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1);
        } else {
            quad(out, pose, red, green, blue, alpha, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0);
            quad(out, pose, red, green, blue, alpha, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
        }
    }

    private static void quad(VertexConsumer out, Matrix4f pose, float red, float green, float blue, float alpha,
            float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3,
            float z3) {
        out.addVertex(pose, x0, y0, z0).setColor(red, green, blue, alpha);
        out.addVertex(pose, x1, y1, z1).setColor(red, green, blue, alpha);
        out.addVertex(pose, x2, y2, z2).setColor(red, green, blue, alpha);
        out.addVertex(pose, x3, y3, z3).setColor(red, green, blue, alpha);
    }

    @Override
    public AABB getRenderBoundingBox(NuclearBombBlockEntity bomb) {
        return bomb.tier().bounds(bomb.getBlockPos(), bomb.facing());
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
