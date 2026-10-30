package net.multyfora.sta.particle;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.centrifuge.BasicCentrifugeBlock;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@OnlyIn(Dist.CLIENT)
public final class AirSealRenderer {

    private static final double EXHALE_SECONDS = 1.6D;
    private static final double INHALE_SECONDS = 1.0D;
    private static final double SEAM_Y = 15.0D / 16.0D;
    private static final double FRONT_Z = 2.0D / 16.0D;
    private static final double HINGE_Z = 15.0D / 16.0D;
    private static final int GL_READ_FRAMEBUFFER = 0x8CA8;
    private static final int GL_DRAW_FRAMEBUFFER = 0x8CA9;
    private static final int[][] BOX_FACES = {
            { 0, 1, 3, 2 }, { 4, 5, 7, 6 }, { 0, 1, 5, 4 }, { 2, 3, 7, 6 }, { 0, 2, 6, 4 }, { 1, 3, 7, 5 } };

    private record Seam(Vec3 origin, Vec3 u, Vec3 n, double half, float taper, float strength) {
    }

    private record Breath(BlockPos pos, Direction facing, boolean inhale, long startTick) {
    }

    private static final double SIDE_HALF = (HINGE_Z - FRONT_Z) / 2.0D;
    private static final double SIDE_Z = (HINGE_Z + FRONT_Z) / 2.0D;
    private static final Seam[] SEAMS = {
            new Seam(new Vec3(0.5D, SEAM_Y, FRONT_Z), new Vec3(1, 0, 0), new Vec3(0, 0, -1), 0.5D, 0.0F, 1.0F),
            new Seam(new Vec3(0.0D, SEAM_Y, SIDE_Z), new Vec3(0, 0, 1), new Vec3(-1, 0, 0), SIDE_HALF, 1.0F, 0.75F),
            new Seam(new Vec3(1.0D, SEAM_Y, SIDE_Z), new Vec3(0, 0, 1), new Vec3(1, 0, 0), SIDE_HALF, 1.0F, 0.75F),
    };

    private static final List<Breath> ACTIVE = new ArrayList<>();
    private static final StaVolumetricLighting.EnvironmentLight ENVIRONMENT =
            new StaVolumetricLighting.EnvironmentLight();

    @Nullable
    private static ShaderInstance shader;
    @Nullable
    private static TextureTarget sceneCopy;

    private AirSealRenderer() {
    }

    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "sta_air_seal"),
                    DefaultVertexFormat.POSITION), loaded -> shader = loaded);
        } catch (IOException | RuntimeException e) {
            SplittheAtom.LOGGER.warn("Failed to load the air seal shader, lids will fall back to particles", e);
            shader = null;
        }
    }

    public static boolean available() {
        return shader != null && BurstRenderTypes.useCustomShader();
    }

    public static void breathe(BlockPos pos, Direction facing, boolean inhale, long gameTime) {
        ACTIVE.add(new Breath(pos.immutable(), facing, inhale, gameTime));
    }

    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ACTIVE.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || shader == null) {
            ACTIVE.clear();
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = level.getGameTime() + partialTick;
        ACTIVE.removeIf(breath -> (now - breath.startTick()) / 20.0D
                > (breath.inhale() ? INHALE_SECONDS : EXHALE_SECONDS) || (now - breath.startTick()) < -40.0D);
        if (ACTIVE.isEmpty() || !available()) {
            return;
        }

        RenderTarget main = mc.getMainRenderTarget();
        if (!copyScene(main)) {
            return;
        }
        ENVIRONMENT.update(level, partialTick);

        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Vector3f forward = camera.getLookVector();

        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, sceneCopy.getColorTextureId());
        RenderSystem.setShaderTexture(1, sceneCopy.getDepthTextureId());
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableCull();
        GL11.glCullFace(GL11.GL_FRONT);

        shader.safeGetUniform("CamForward").set(forward.x(), forward.y(), forward.z());
        shader.safeGetUniform("SunDir").set(ENVIRONMENT.sunDirX, ENVIRONMENT.sunDirY, ENVIRONMENT.sunDirZ);
        shader.safeGetUniform("SunColor").set(ENVIRONMENT.sunR * ENVIRONMENT.directStrength,
                ENVIRONMENT.sunG * ENVIRONMENT.directStrength, ENVIRONMENT.sunB * ENVIRONMENT.directStrength);
        shader.safeGetUniform("SkyColor").set(ENVIRONMENT.skyR * ENVIRONMENT.ambientStrength,
                ENVIRONMENT.skyG * ENVIRONMENT.ambientStrength, ENVIRONMENT.skyB * ENVIRONMENT.ambientStrength);

        for (Breath breath : ACTIVE) {
            float age = (float) Math.max(0.0D, (now - breath.startTick()) / 20.0D);
            int light = StaVolumetricLighting.smoothLightAt(level, breath.pos().getX() + 0.5D,
                    breath.pos().getY() + 1.1D, breath.pos().getZ() + 0.5D);
            shader.safeGetUniform("LightLevel").set(((light >>> 16) & 0xFF) / 240.0F, (light & 0xFF) / 240.0F);
            shader.safeGetUniform("Age").set(age);
            shader.safeGetUniform("Mode").set(breath.inhale() ? 1 : 0);
            for (Seam seam : SEAMS) {
                drawSeam(breath, seam, cam, age);
            }
        }

        GL11.glCullFace(GL11.GL_BACK);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static boolean copyScene(RenderTarget main) {
        if (main == null || main.width <= 0 || main.height <= 0) {
            return false;
        }
        if (sceneCopy == null || sceneCopy.width != main.width || sceneCopy.height != main.height) {
            if (sceneCopy != null) {
                sceneCopy.destroyBuffers();
            }
            sceneCopy = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        }
        GlStateManager._glBindFramebuffer(GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL_DRAW_FRAMEBUFFER, sceneCopy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, sceneCopy.width, sceneCopy.height,
                GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        main.bindWrite(false);
        return true;
    }

    private static void drawSeam(Breath breath, Seam seam, Vec3 cam, float age) {
        Vec3 up = new Vec3(0, 1, 0);
        seam = new Seam(BasicCentrifugeBlock.orientPoint(seam.origin(), breath.facing()),
                BasicCentrifugeBlock.orient(seam.u(), breath.facing()),
                BasicCentrifugeBlock.orient(seam.n(), breath.facing()), seam.half(), seam.taper(), seam.strength());
        Vec3 origin = Vec3.atLowerCornerOf(breath.pos()).add(seam.origin()).subtract(cam);
        Vec3 min;
        Vec3 max;
        if (breath.inhale()) {
            min = new Vec3(-seam.half() - 0.1D, -0.02D, -0.4D);
            max = new Vec3(seam.half() + 0.1D, 0.45D, 0.45D);
        } else {
            double reach = 0.6D * (1.0D - Math.exp(-age / 0.16D)) + 0.12D;
            double spread = 0.014D + 0.16D * reach;
            double lip = spread * 0.85D + 0.02D;
            double top = 0.06D * reach + 0.04D * age + 2.2D * spread + lip;
            min = new Vec3(-seam.half() - 0.1D, -0.02D, -Math.min(0.1D, 2.2D * spread + lip));
            max = new Vec3(seam.half() + 0.1D, reach + lip, top);
        }

        shader.safeGetUniform("SeamOrigin").set((float) origin.x, (float) origin.y, (float) origin.z);
        shader.safeGetUniform("SeamU").set((float) seam.u().x, (float) seam.u().y, (float) seam.u().z);
        shader.safeGetUniform("SeamN").set((float) seam.n().x, (float) seam.n().y, (float) seam.n().z);
        shader.safeGetUniform("SeamH").set(0.0F, 1.0F, 0.0F);
        shader.safeGetUniform("SeamHalf").set((float) seam.half());
        shader.safeGetUniform("Taper").set(seam.taper());
        shader.safeGetUniform("Strength").set(seam.strength());
        shader.safeGetUniform("BoxMin").set((float) min.x, (float) min.y, (float) min.z);
        shader.safeGetUniform("BoxMax").set((float) max.x, (float) max.y, (float) max.z);

        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            double lu = (i & 1) == 0 ? min.x : max.x;
            double ln = (i & 2) == 0 ? min.y : max.y;
            double lh = (i & 4) == 0 ? min.z : max.z;
            corners[i] = origin.add(seam.u().scale(lu)).add(seam.n().scale(ln)).add(up.scale(lh));
        }
        Vec3 centre = origin.add(seam.u().scale((min.x + max.x) / 2.0D)).add(seam.n().scale((min.y + max.y) / 2.0D))
                .add(up.scale((min.z + max.z) / 2.0D));

        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (int[] face : BOX_FACES) {
            Vec3 a = corners[face[0]];
            Vec3 b = corners[face[1]];
            Vec3 c = corners[face[2]];
            Vec3 d = corners[face[3]];
            Vec3 faceCentre = a.add(b).add(c).add(d).scale(0.25D);
            Vec3 outward = faceCentre.subtract(centre);
            boolean counterClockwise = b.subtract(a).cross(c.subtract(a)).dot(outward) > 0.0D;
            Vec3[] ordered = counterClockwise ? new Vec3[] { a, b, c, d } : new Vec3[] { a, d, c, b };
            for (Vec3 v : ordered) {
                builder.addVertex((float) v.x, (float) v.y, (float) v.z);
            }
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }
}
