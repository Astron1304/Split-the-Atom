package net.multyfora.sta.bomb;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import org.joml.Matrix4f;

import net.neoforged.neoforge.client.event.ModelEvent;

public class NuclearBombRenderer implements BlockEntityRenderer<NuclearBombBlockEntity> {

    public static final PartialModel NEEDLE_MEDIUM = PartialModel
            .of(ResourceLocation.fromNamespaceAndPath("sta", "block/nuclear_bomb/needle_medium"));
    public static final PartialModel NEEDLE_LARGE = PartialModel
            .of(ResourceLocation.fromNamespaceAndPath("sta", "block/nuclear_bomb/needle_large"));
    private static final Map<String, PartialModel> FUSES = new HashMap<>();
    private static final Map<String, PartialModel> FRAMES = new HashMap<>();
    private static final Map<String, PartialModel> DECALS = new HashMap<>();
    private static final NuclearBombTier[] BOMBS = {NuclearBombTier.SMALL, NuclearBombTier.MEDIUM, NuclearBombTier.LARGE};

    static {
        for (NuclearBombTier tier : BOMBS) {
            String name = tier.getSerializedName();
            for (int[] a : NuclearBombFittings.frameAnchors(tier)) {
                for (BombCasing casing : BombCasing.values()) {
                    String key = frameKey(tier, casing, a);
                    FRAMES.put(key, PartialModel.of(ResourceLocation.fromNamespaceAndPath("sta", "block/nuclear_bomb/frame/" + key)));
                }
            }
            DECALS.put(name + "/none", PartialModel.of(ResourceLocation.fromNamespaceAndPath("sta", "block/nuclear_bomb/decal/" + name + "/none")));
            for (DyeColor dye : DyeColor.values()) {
                String key = name + "/" + dye.getSerializedName();
                DECALS.put(key, PartialModel.of(ResourceLocation.fromNamespaceAndPath("sta", "block/nuclear_bomb/decal/" + key)));
            }
        }
        for (NuclearBombTier tier : BOMBS) {
            for (BombFuse fuse : BombFuse.values()) {
                if (fuse.present()) {
                    String key = tier.getSerializedName() + "_" + fuse.getSerializedName();
                    FUSES.put(key, PartialModel.of(ResourceLocation.fromNamespaceAndPath("sta", "block/nuclear_bomb/fuse/" + key)));
                }
            }
        }
    }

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
        for (PartialModel fuse : FUSES.values()) {
            event.register(ModelResourceLocation.standalone(fuse.modelLocation()));
        }
        for (PartialModel frame : FRAMES.values()) {
            event.register(ModelResourceLocation.standalone(frame.modelLocation()));
        }
        for (PartialModel decal : DECALS.values()) {
            event.register(ModelResourceLocation.standalone(decal.modelLocation()));
        }
    }

    private static String frameKey(NuclearBombTier tier, BombCasing casing, int[] a) {
        return tier.getSerializedName() + "/" + casing.getSerializedName() + "/part_" + a[0] + "_" + a[1] + "_" + a[2];
    }

    private static void renderAt(NuclearBombBlockEntity bomb, PartialModel model, int[] a, BlockState state, PoseStack ms,
            VertexConsumer out, int fallback) {
        if (model == null) {
            return;
        }
        int light = fallback;
        if (bomb.getLevel() != null) {
            BlockPos cell = bomb.tier().world(bomb.getBlockPos(), a[0], a[1], a[2], bomb.facing());
            light = LevelRenderer.getLightColor(bomb.getLevel(), cell);
        }
        ms.pushPose();
        ms.translate(a[0] * 16.0F, a[1] * 16.0F, a[2] * 16.0F);
        ms.scale(16.0F, 16.0F, 16.0F);
        ms.translate(-0.5D, -0.5D, -0.5D);
        CachedBuffers.partial(model, state).light(light).renderInto(ms, out);
        ms.popPose();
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
        for (int[] a : NuclearBombFittings.frameAnchors(tier)) {
            renderAt(bomb, FRAMES.get(frameKey(tier, bomb.casing(), a)), a, state, ms, solid, light);
        }
        DyeColor dye = bomb.dye();
        renderAt(bomb, DECALS.get(tier.getSerializedName() + "/" + (dye == null ? "none" : dye.getSerializedName())),
                NuclearBombFittings.decalAnchor(tier), state, ms, solid, light);
        BombFuse type = bomb.fuseType();
        NuclearBombFittings.Fuse fuse = NuclearBombFittings.fuse(tier, type);
        PartialModel model = FUSES.get(tier.getSerializedName() + "_" + type.getSerializedName());
        if (fuse != null && model != null) {
            ms.pushPose();
            ms.translate(fuse.anchor()[0], fuse.anchor()[1], fuse.anchor()[2]);
            ms.scale(16.0F, 16.0F, 16.0F);
            ms.translate(-0.5D, -0.5D, -0.5D);
            CachedBuffers.partial(model, state).light(light).renderInto(ms, solid);
            ms.popPose();
            float sweep = type == BombFuse.ALTITUDE ? altimeter(bomb) : ticked(progress, bomb.timerSeconds());
            for (float[] g : fuse.gauges()) {
                ms.pushPose();
                ms.translate(g[0], g[1], g[2]);
                ms.mulPose(Axis.ZP.rotationDegrees(NEEDLE_REST + NEEDLE_SWEEP * sweep));
                ms.scale(16.0F, 16.0F, 16.0F);
                ms.translate(-0.5D, -0.5D, -0.5D);
                CachedBuffers.partial(tier == NuclearBombTier.LARGE ? NEEDLE_LARGE : NEEDLE_MEDIUM, state).light(light)
                        .renderInto(ms, solid);
                ms.popPose();
            }
        }
        if (bomb.armed()) {
            VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
            Matrix4f pose = ms.last().pose();
            float beat = bomb.counting() ? spin : (bomb.getLevel() == null ? 0.0F
                    : ((bomb.getLevel().getGameTime() % 40L) + partialTick) / 40.0F);
            float flash = 0.5F + 0.5F * Mth.sin((bomb.counting() ? LAMP_FLASHES : 1.0F) * Mth.TWO_PI * beat);
            float lamp = 0.25F + 0.75F * flash;
            if (fuse != null) {
                for (float[] b : fuse.lamps()) {
                    box(glow, pose, b, 1.0F, 0.27F, 0.45F, lamp);
                }
                for (float[] b : fuse.arms()) {
                    arm(glow, pose, b, 1.0F, 0.27F, 0.45F, lamp);
                }
            }
            float surge = bomb.counting() ? 0.15F + 0.75F * progress * progress : 0.2F + 0.15F * flash;
            for (float[] b : NuclearBombFittings.windows(tier)) {
                box(glow, pose, b, 0.45F, 1.0F, 0.5F, surge * (0.75F + 0.25F * flash));
            }
            if (dye == DyeColor.BLACK) {
                for (float[] b : NuclearBombFittings.eyes(tier)) {
                    box(glow, pose, b, 1.0F, 0.18F, 0.08F, 0.35F + 0.65F * flash);
                }
            }
        }
        ms.popPose();
    }

    private static float altimeter(NuclearBombBlockEntity bomb) {
        if (bomb.getLevel() == null) {
            return 0.0F;
        }
        double floor = bomb.getLevel().getMinBuildHeight();
        double span = bomb.getLevel().getMaxBuildHeight() - floor;
        return (float) Mth.clamp((bomb.burstPoint().y - floor) / span, 0.0D, 1.0D);
    }

    private static float ticked(float progress, int seconds) {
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
        return 256;
    }
}
