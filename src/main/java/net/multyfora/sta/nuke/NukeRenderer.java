package net.multyfora.sta.nuke;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL33;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaClientConfig;
import net.multyfora.sta.particle.BurstRenderTypes;

import net.minecraft.client.Camera;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@OnlyIn(Dist.CLIENT)
public final class NukeRenderer {

    private static final int NOISE_UNIT = 10;
    private static final int LIGHT_UNIT = 11;
    private static final int GL_RGBA16F = 0x881A;
    private static final int GL_R32F = 0x822E;
    private static final int GL_RED = 0x1903;
    private static final int GL_FLOAT = 0x1406;
    private static final int IDLE_FRAMES_BEFORE_RELEASE = 600;
    private static final double PROXY_RADIUS = 62.0D * NukeScale.CLOUD;
    private static final double PROXY_TOP = 80.0D * NukeScale.CLOUD;
    private static final double MAX_VIEW_DISTANCE = 6000.0D;
    private static final float EMISSION = 160.0F;
    private static final double MAX_FIRE_RADIANCE = 2500.0D;
    private static final float[] BLOOM = { 0.055F, 0.05F, 0.045F, 0.04F };
    private static final double TOON_FIRE_RADIANCE = 30.0D;
    private static final float TOON_AIR_SCATTER = 0.0006F;
    private static final float[] TOON_BLOOM = { 0.16F, 0.15F, 0.14F, 0.13F };
    private static final float TOON_ART_PIXEL = 0.95F;

    @Nullable
    private static ShaderInstance volumeShader;
    @Nullable
    private static ShaderInstance blurShader;
    @Nullable
    private static ShaderInstance compositeShader;
    @Nullable
    private static ShaderInstance lightShader;
    @Nullable
    private static ShaderInstance toonShader;
    @Nullable
    private static ShaderInstance depthShader;
    @Nullable
    private static ShaderInstance dustShader;
    @Nullable
    private static ShaderInstance toonDustShader;
    @Nullable
    private static ShaderInstance noiseShader;
    private static int lightGrid;
    private static int lightFramebuffer;
    private static int gridX;
    private static int gridY;
    private static int gridZ;

    @Nullable
    private static VertexBuffer cube;
    @Nullable
    private static VertexBuffer screenQuad;

    @Nullable
    private static TextureTarget sceneCopy;
    @Nullable
    private static TextureTarget sceneDepth;
    @Nullable
    private static TextureTarget volumeTarget;
    @Nullable
    private static TextureTarget volumeFar;
    @Nullable
    private static TextureTarget volumeNear;
    @Nullable
    private static TextureTarget dustFront;
    @Nullable
    private static TextureTarget dustBack;
    private static final TextureTarget[] BLOOM_A = new TextureTarget[4];
    private static final TextureTarget[] BLOOM_B = new TextureTarget[4];
    private static int idleFrames;
    private static final Map<Integer, int[]> SAMPLER_LOCATIONS = new HashMap<>();
    @Nullable
    private static BakeKey lastBake;
    private static int bakePhase;
    private static int bakedSlices;

    private record Visible(NukeClient.Blast blast, double age, Vec3 rel, double distance) {
    }

    private record Light(Vector3f dir, Vector3f colour, Vector3f sky, Vector3f haze, float day) {
    }

    private record Tier(boolean toon, float resolution, int gridX, int gridY, int gridZ, float stepScale,
            int maxSteps, int localSteps, boolean detail, int bloomLevels, int raySamples, int dustSteps,
            int shadowTaps, int bakeSlices, float dustResolution, float dustSpacing, float minStep,
            boolean shadowDetail, float sparseStep, float nearResolution) {

        static Tier of(StaClientConfig.Quality quality) {
            return switch (quality) {
                case LOW -> new Tier(true, 1.0F, 0, 0, 0, 0.0F, 0, 0, false, 2, 0, 64, 0, 1, 0.5F, 0.0F, 0.0F, false,
                        1.0F, 1.0F);
                case MEDIUM -> new Tier(false, 0.32F, 80, 112, 80, 3.2F, 300, 0, false, 3, 12, 56, 4, 12, 0.28F, 1.8F, 0.75F,
                        false, 2.4F, 0.24F);
                case HIGH -> new Tier(false, 0.6F, 128, 160, 128, 2.2F, 650, 2, true, 4, 32, 144, 8, 4, 0.45F, 0.9F, 0.3F,
                        false, 2.2F, 0.6F);
                case CINEMATIC -> new Tier(false, 1.0F, 232, 232, 232, 1.5F, 950, 6, true, 4, 48, 192, 8, 1, 1.0F,
                        0.0F, 0.09F, true, 1.0F, 1.0F);
            };
        }
    }

    private record Fire(Vec3 pos, float[] colour, float radiance, double radius, double fireball, double rise) {

        static Fire of(Visible visible, Tier tier) {
            NukeClient.Blast blast = visible.blast();
            double tau = visible.age() / blast.cloudTimeScale;
            double s = blast.scale;
            double fireballW = 1.0D - smoothstep(1.4D, 7.5D, tau);
            double fireball = 7.0D * Math.pow(1.0D - Math.exp(-tau / 0.11D), 0.42D);
            double tube = (4.3D + 2.2D * (1.0D - Math.exp(-tau / 18.0D))) * NukeScale.CLOUD;
            double height = blast.burstHeight();
            double rise = NukeClient.cloudRise(tau)
                    + (1.0D - smoothstep(4.0D, 12.0D, height)) * 1.2D * smoothstep(0.3D, 3.0D, tau);
            double kelvin = NukeClient.coreTemperature(tau);
            double hidden = 1.0D - 0.55D * smoothstep(1.5D, 14.0D, tau);
            float radiance = (float) Math.min(NukeClient.glow(kelvin) * EMISSION * hidden * NukeClient.pulse(visible.age()),
                    tier.toon() ? TOON_FIRE_RADIANCE : MAX_FIRE_RADIANCE);
            Vec3 pos = visible.rel().add(0.0D, rise * s, 0.0D);
            double radius = s * Math.max(0.3D, Mth.lerp(fireballW, tube * 0.8D, fireball));
            return new Fire(pos, NukeClient.blackbody(kelvin), radiance, radius, fireball, rise);
        }

        void apply(ShaderInstance shader) {
            shader.safeGetUniform("FirePos").set((float) pos.x, (float) pos.y, (float) pos.z);
            shader.safeGetUniform("FireRadiance").set(colour[0] * radiance, colour[1] * radiance, colour[2] * radiance);
            shader.safeGetUniform("FireRadius").set((float) radius);
        }

        double luminance() {
            return (0.2D * colour[0] + 0.7D * colour[1] + 0.1D * colour[2]) * radiance;
        }
    }

    private record BakeKey(int blast, double age, float lightX, float lightY, float lightZ, int gridX, int gridY,
            int gridZ) {
    }

    private static final List<Visible> VISIBLE = new ArrayList<>();

    private NukeRenderer() {
    }

    public static void onRegisterShaders(RegisterShadersEvent event) {
        volumeShader = null;
        blurShader = null;
        compositeShader = null;
        lightShader = null;
        toonShader = null;
        depthShader = null;
        dustShader = null;
        toonDustShader = null;
        noiseShader = null;
        SAMPLER_LOCATIONS.clear();
        lastBake = null;
        load(event, "sta_nuke_toon", DefaultVertexFormat.POSITION, loaded -> toonShader = loaded);
        load(event, "sta_nuke_light", DefaultVertexFormat.POSITION, loaded -> lightShader = loaded);
        load(event, "sta_nuke_volume", DefaultVertexFormat.POSITION, loaded -> volumeShader = loaded);
        load(event, "sta_cherenkov_blur", DefaultVertexFormat.POSITION, loaded -> blurShader = loaded);
        load(event, "sta_nuke_composite", DefaultVertexFormat.POSITION, loaded -> compositeShader = loaded);
        load(event, "sta_nuke_depth", DefaultVertexFormat.POSITION, loaded -> depthShader = loaded);
        load(event, "sta_nuke_dust", DefaultVertexFormat.POSITION, loaded -> dustShader = loaded);
        load(event, "sta_nuke_toon_dust", DefaultVertexFormat.POSITION, loaded -> toonDustShader = loaded);
        load(event, "sta_nuke_noise", DefaultVertexFormat.POSITION, loaded -> noiseShader = loaded);
    }

    private static void load(RegisterShadersEvent event, String name, VertexFormat format,
            Consumer<ShaderInstance> onLoaded) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, name), format), onLoaded);
        } catch (IOException | RuntimeException e) {
            SplittheAtom.LOGGER.warn("Failed to load the {} shader, detonations will not be drawn", name, e);
        }
    }

    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        try {
            render(event);
        } finally {
            NukeLodDepth.endFrame();
        }
    }

    private static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != null) {
            NukeNoise.prewarm(noiseShader);
        }
        if (NukeClient.isEmpty() || level == null) {
            if (sceneCopy != null && ++idleFrames > IDLE_FRAMES_BEFORE_RELEASE) {
                releaseTargets();
            }
            return;
        }
        Tier tier = Tier.of(StaClientConfig.nukeQuality());
        if (blurShader == null || compositeShader == null || depthShader == null
                || (tier.toon() ? toonShader == null || toonDustShader == null
                        : volumeShader == null || lightShader == null || dustShader == null)) {
            return;
        }
        RenderTarget main = mc.getMainRenderTarget();
        if (main.width <= 0 || main.height <= 0) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = NukeClient.frameTime(partialTick);
        NukeClient.prune(level, now);
        if (NukeClient.isEmpty()) {
            return;
        }
        idleFrames = 0;
        ensureResources(main, tier);

        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Matrix4f modelView = new Matrix4f(event.getModelViewMatrix());
        Matrix4f projection = new Matrix4f(event.getProjectionMatrix());
        Matrix4f viewProj = new Matrix4f(projection).mul(modelView);
        collectVisible(event, cam, now);
        Visible primary = VISIBLE.isEmpty() ? null : VISIBLE.get(VISIBLE.size() - 1);
        if (primary == null) {
            return;
        }
        volumeTarget = pickVolumeTarget();
        Light light = light(level, cam, partialTick);
        int framebuffer = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        int noise = NukeNoise.texture(noiseShader);

        copyScene(main, framebuffer);
        resetSamplerObjects();
        mergeDepth(main, projection);
        bindVolumes(noise, tier.toon() ? 0 : lightGrid);
        Fire fire = Fire.of(primary, tier);
        float toonPixel = toonPixel(primary, fire, projection, main.height);
        drawDust(primary, fire, viewProj, camera, light, tier, main, toonPixel);
        drawVolumes(modelView, projection, camera, light, tier);
        drawBloom(tier);
        composite(main, framebuffer, primary, fire, viewProj, camera, light, tier, toonPixel);
        bindVolumes(0, 0);
        restoreState();
    }

    private static void collectVisible(RenderLevelStageEvent event, Vec3 cam, double now) {
        VISIBLE.clear();
        for (NukeClient.Blast blast : NukeClient.blasts()) {
            double age = blast.age(now);
            if (age < 0.0D) {
                continue;
            }
            Vec3 rel = blast.pos.subtract(cam);
            double distance = rel.length();
            if (distance > MAX_VIEW_DISTANCE * Math.max(1.0D, blast.scale * 0.5D)) {
                continue;
            }
            VISIBLE.add(new Visible(blast, age, rel, distance));
        }
        VISIBLE.sort((a, b) -> Double.compare(b.distance() / b.blast().scale, a.distance() / a.blast().scale));
    }

    private static TextureTarget pickVolumeTarget() {
        return volumeNear != null && VolumeBudget.near() ? volumeNear : volumeFar;
    }

    private static AABB proxy(NukeClient.Blast blast) {
        double r = PROXY_RADIUS * blast.scale;
        double bottom = Math.min(blast.groundY, blast.pos.y - 12.0D * blast.scale) - 1.0D;
        return new AABB(blast.pos.x - r, bottom, blast.pos.z - r, blast.pos.x + r,
                blast.pos.y + PROXY_TOP * blast.scale, blast.pos.z + r);
    }

    private static void copyScene(RenderTarget main, int framebuffer) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneCopy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, sceneCopy.width, sceneCopy.height,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
    }

    private static void resetSamplerObjects() {
        for (int unit = 0; unit < 10; unit++) {
            GL33.glBindSampler(unit, 0);
        }
        GL33.glBindSampler(NOISE_UNIT, 0);
        GL33.glBindSampler(LIGHT_UNIT, 0);
    }

    private static void mergeDepth(RenderTarget main, Matrix4f projection) {
        boolean shaderPack = BurstRenderTypes.isExternalShaderPackActive();
        NukeLodDepth.Source dh = NukeLodDepth.distantHorizons(shaderPack);
        NukeLodDepth.Source voxy = NukeLodDepth.voxy();

        sceneDepth.bindWrite(true);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        ShaderInstance shader = depthShader;
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, main.getDepthTextureId());
        RenderSystem.setShaderTexture(1, dh == null ? 0 : dh.texture());
        RenderSystem.setShaderTexture(2, voxy == null ? 0 : voxy.texture());
        shader.safeGetUniform("McInvProj").set(new Matrix4f(projection).invert());
        if (dh != null) {
            shader.safeGetUniform("DhInvProj").set(dh.inverseProjection());
            shader.safeGetUniform("DhParams").set(1.0F, dh.ndcScale(), dh.ndcBias(), dh.skyDepth());
        } else {
            shader.safeGetUniform("DhParams").set(0.0F, 2.0F, -1.0F, 1.0F);
        }
        if (voxy != null) {
            shader.safeGetUniform("VoxyInvProj").set(voxy.inverseProjection());
        }
        shader.safeGetUniform("VoxyActive").set(voxy != null ? 1.0F : 0.0F);
        setSamplers(shader);
        drawScreenQuad(shader);
    }

    private static void drawVolumes(Matrix4f modelView, Matrix4f projection, Camera camera, Light light, Tier tier) {
        volumeTarget.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        volumeTarget.clear(Minecraft.ON_OSX);
        boolean timed = false;
        for (Visible visible : VISIBLE) {
            if (tier.toon()) {
                drawVolume(toonShader, visible, modelView, projection, camera, light, tier);
            } else {
                bakeLight(visible, light, tier);
                if (!timed && volumeNear != null) {
                    VolumeBudget.begin();
                    timed = true;
                }
                drawVolume(volumeShader, visible, modelView, projection, camera, light, tier);
            }
        }
        if (timed) {
            VolumeBudget.end(volumeTarget == volumeNear
                    ? (double) volumeFar.width * volumeFar.height / ((double) volumeNear.width * volumeNear.height)
                    : 1.0D);
        }
    }

    private static void bakeLight(Visible visible, Light light, Tier tier) {
        BakeKey key = new BakeKey(visible.blast().id, visible.age(), light.dir().x(), light.dir().y(),
                light.dir().z(), gridX, gridY, gridZ);
        int slices = tier.bakeSlices();
        boolean sameBlast = lastBake != null && lastBake.blast() == key.blast() && lastBake.gridX() == key.gridX()
                && lastBake.gridY() == key.gridY() && lastBake.gridZ() == key.gridZ();
        if (VISIBLE.size() > 1 || !sameBlast) {
            slices = 1;
            bakedSlices = 0;
        } else if (key.equals(lastBake)) {
            if (bakedSlices >= slices) {
                return;
            }
        } else {
            bakedSlices = 0;
        }
        lastBake = key;
        bakedSlices++;
        bakePhase = (bakePhase + 1) % slices;
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, lightFramebuffer);
        RenderSystem.viewport(0, 0, gridX, gridY);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> lightShader);
        setCommon(lightShader, visible, light);
        setGrid(lightShader, visible.blast());
        for (int layer = bakePhase; layer < gridZ; layer += slices) {
            GL30.glFramebufferTextureLayer(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, lightGrid, 0, layer);
            lightShader.safeGetUniform("Layer").set((float) layer);
            setSamplers(lightShader);
            drawScreenQuad(lightShader);
        }
    }

    private static void setGrid(ShaderInstance shader, NukeClient.Blast blast) {
        shader.safeGetUniform("GridSize").set((float) gridX, (float) gridY, (float) gridZ);
        AABB box = proxy(blast);
        double s = blast.scale;
        shader.safeGetUniform("GridMin").set((float) ((box.minX - blast.pos.x) / s), (float) ((box.minY - blast.pos.y) / s),
                (float) ((box.minZ - blast.pos.z) / s));
        shader.safeGetUniform("GridMax").set((float) ((box.maxX - blast.pos.x) / s), (float) ((box.maxY - blast.pos.y) / s),
                (float) ((box.maxZ - blast.pos.z) / s));
    }

    private static void drawVolume(ShaderInstance shader, Visible visible, Matrix4f modelView, Matrix4f projection,
            Camera camera, Light light, Tier tier) {
        volumeTarget.bindWrite(true);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableCull();
        GL11.glCullFace(GL11.GL_FRONT);

        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, sceneDepth.getColorTextureId());
        Vector3f forward = camera.getLookVector();
        float pixelAngle = 2.0F / (projection.m11() * volumeTarget.height);
        Vec3 cam = camera.getPosition();
        shader.safeGetUniform("TargetSize").set((float) volumeTarget.width, (float) volumeTarget.height);
        shader.safeGetUniform("CamForward").set(forward.x(), forward.y(), forward.z());
        shader.safeGetUniform("PixelAngle").set(pixelAngle);
        shader.safeGetUniform("HazeColour").set(light.haze());
        shader.safeGetUniform("HazeDensity").set(0.0006F);
        shader.safeGetUniform("StepScale").set(tier.stepScale());
        shader.safeGetUniform("MinStep").set(tier.minStep());
        shader.safeGetUniform("SparseStep").set(tier.sparseStep());
        shader.safeGetUniform("MaxSteps").set((float) tier.maxSteps());
        shader.safeGetUniform("LocalSteps").set((float) tier.localSteps());
        shader.safeGetUniform("Detail").set(tier.detail() ? (tier.shadowDetail() ? 1.0F : 0.5F) : 0.0F);
        setCloudBand(shader, cam);
        shader.safeGetUniform("GroundColor").set(light.day() * 0.32F + 0.01F, light.day() * 0.28F + 0.01F,
                light.day() * 0.23F + 0.012F);

        AABB box = proxy(visible.blast());
        setCommon(shader, visible, light);
        setGrid(shader, visible.blast());
        shader.safeGetUniform("ProxyMin").set((float) (box.minX - cam.x), (float) (box.minY - cam.y),
                (float) (box.minZ - cam.z));
        shader.safeGetUniform("ProxyMax").set((float) (box.maxX - cam.x), (float) (box.maxY - cam.y),
                (float) (box.maxZ - cam.z));
        setSamplers(shader);
        GL11.glEnable(GL32.GL_DEPTH_CLAMP);
        cube.bind();
        cube.drawWithShader(modelView, projection, shader);
        VertexBuffer.unbind();
        GL11.glDisable(GL32.GL_DEPTH_CLAMP);
        GL11.glCullFace(GL11.GL_BACK);
    }

    private static void setCloudBand(ShaderInstance shader, Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        float cloudY = level == null ? Float.NaN : level.effects().getCloudHeight();
        if (Float.isNaN(cloudY) || mc.options.getCloudsType() == CloudStatus.OFF
                || BurstRenderTypes.isExternalShaderPackActive()) {
            shader.safeGetUniform("CloudBand").set(0.0F, 0.0F);
        } else {
            shader.safeGetUniform("CloudBand").set((float) (cloudY - 0.5D - cam.y), (float) (cloudY + 4.5D - cam.y));
        }
    }

    private static void setCommon(ShaderInstance shader, Visible visible, Light light) {
        NukeClient.Blast blast = visible.blast();
        shader.safeGetUniform("Burst").set((float) visible.rel().x, (float) visible.rel().y, (float) visible.rel().z);
        shader.safeGetUniform("Scale").set((float) blast.scale);
        shader.safeGetUniform("GroundQ").set((float) -blast.burstHeight());
        shader.safeGetUniform("SolidQ").set((float) -blast.solidHeight());
        shader.safeGetUniform("Tau").set((float) (visible.age() / blast.cloudTimeScale));
        shader.safeGetUniform("Seconds").set((float) visible.age());
        shader.safeGetUniform("Seed").set(blast.seed);
        shader.safeGetUniform("ShockR").set((float) (NukeScale.shockRadius(blast.power, visible.age()) / blast.scale));
        shader.safeGetUniform("LightDir").set(light.dir());
        shader.safeGetUniform("LightColor").set(light.colour());
        shader.safeGetUniform("SkyColor").set(light.sky());
        float windAngle = blast.seed * 2.3F;
        shader.safeGetUniform("Wind").set(Mth.cos(windAngle), Mth.sin(windAngle));
    }

    private static void drawBloom(Tier tier) {
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderTarget source = volumeTarget;
        float spread = 1.0F;
        for (int i = 0; i < tier.bloomLevels(); i++) {
            blurPass(source, BLOOM_A[i], 0, 1.0F / source.width, 1.0F / source.height);
            blurPass(BLOOM_A[i], BLOOM_B[i], 1, spread / BLOOM_A[i].width, 0.0F);
            blurPass(BLOOM_B[i], BLOOM_A[i], 1, 0.0F, spread / BLOOM_A[i].height);
            source = BLOOM_A[i];
            spread += 0.4F;
        }
    }

    private static void blurPass(RenderTarget source, RenderTarget destination, int mode, float stepX, float stepY) {
        destination.bindWrite(true);
        RenderSystem.setShader(() -> blurShader);
        RenderSystem.setShaderTexture(0, source.getColorTextureId());
        blurShader.safeGetUniform("Mode").set(mode);
        blurShader.safeGetUniform("TexelStep").set(stepX, stepY);
        drawScreenQuad(blurShader);
    }

    private static float toonPixel(Visible primary, Fire fire, Matrix4f projection, int height) {
        float pixelAngle = 2.0F / (projection.m11() * height);
        double artDistance = Math.max(fire.pos().length() / primary.blast().scale, 10.0D);
        return (float) Math.max(TOON_ART_PIXEL / artDistance / pixelAngle, 2.0D);
    }

    private static void drawDust(Visible primary, Fire fire, Matrix4f viewProj, Camera camera, Light light, Tier tier,
            RenderTarget main, float toonPixel) {
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        ShaderInstance shader = tier.toon() ? toonDustShader : dustShader;
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(1, sceneDepth.getColorTextureId());
        setCommon(shader, primary, light);
        fire.apply(shader);
        shader.safeGetUniform("InvViewProj").set(new Matrix4f(viewProj).invert());
        Vector3f forward = camera.getLookVector();
        shader.safeGetUniform("CamForward").set(forward.x(), forward.y(), forward.z());
        shader.safeGetUniform("DustSteps").set((float) tier.dustSteps());
        shader.safeGetUniform("DustSpacing").set(tier.dustSpacing());
        int cellsX = 0;
        int cellsY = 0;
        if (tier.toon()) {
            Vector3f burstScreen = project(viewProj, primary.rel());
            shader.safeGetUniform("ScreenSize").set((float) main.width, (float) main.height);
            shader.safeGetUniform("BurstScreen").set(burstScreen.x(), burstScreen.y());
            shader.safeGetUniform("ToonPixel").set(toonPixel);
            cellsX = Math.min(dustFront.width, (int) Math.ceil(main.width / toonPixel) + 2);
            cellsY = Math.min(dustFront.height, (int) Math.ceil(main.height / toonPixel) + 2);
        }
        for (int layer = 0; layer < 2; layer++) {
            (layer == 0 ? dustFront : dustBack).bindWrite(true);
            if (tier.toon()) {
                RenderSystem.viewport(0, 0, cellsX, cellsY);
            }
            shader.safeGetUniform("Layer").set((float) layer);
            setSamplers(shader);
            drawScreenQuad(shader);
        }
    }

    private static void composite(RenderTarget main, int framebuffer, Visible primary, Fire fire, Matrix4f viewProj,
            Camera camera, Light light, Tier tier, float toonPixel) {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        RenderSystem.viewport(0, 0, main.width, main.height);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        ShaderInstance shader = compositeShader;
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, sceneCopy.getColorTextureId());
        RenderSystem.setShaderTexture(1, sceneDepth.getColorTextureId());
        RenderSystem.setShaderTexture(2, volumeTarget.getColorTextureId());
        for (int i = 0; i < BLOOM_A.length; i++) {
            RenderSystem.setShaderTexture(3 + i, BLOOM_A[i].getColorTextureId());
        }
        RenderSystem.setShaderTexture(7, dustFront.getColorTextureId());
        RenderSystem.setShaderTexture(8, dustBack.getColorTextureId());

        NukeClient.Blast blast = primary.blast();
        double age = primary.age();
        double tau = age / blast.cloudTimeScale;
        double s = blast.scale;
        Vec3 rel = primary.rel();
        setCommon(shader, primary, light);
        setGrid(shader, blast);
        shader.safeGetUniform("InvViewProj").set(new Matrix4f(viewProj).invert());
        shader.safeGetUniform("ScreenSize").set((float) main.width, (float) main.height);
        Vector3f forward = camera.getLookVector();
        shader.safeGetUniform("CamForward").set(forward.x(), forward.y(), forward.z());
        setCloudBand(shader, camera.getPosition());

        fire.apply(shader);
        shader.safeGetUniform("AirScatter").set(tier.toon() ? TOON_AIR_SCATTER : 0.00025F);

        double shock = NukeScale.shockRadius(blast.power, age);
        double lens = 0.9D / (1.0D + Math.pow(shock / (30.0D * s), 1.6D)) * smoothstep(0.0D, 0.04D, age);
        shader.safeGetUniform("ShockRadius").set((float) shock);
        shader.safeGetUniform("ShockStrength").set((float) lens);
        Vector3f burstScreen = project(viewProj, rel);
        shader.safeGetUniform("BurstScreen").set(burstScreen.x(), burstScreen.y());
        shader.safeGetUniform("HazeStrength").set((float) (smoothstep(0.0D, 0.3D, tau) * (1.0D - smoothstep(8.0D, 40.0D, tau))));
        float shadows = tier.toon() ? 0.0F : (float) (light.day() * smoothstep(5.0D, 16.0D, tau) * 0.9D);
        shader.safeGetUniform("ShadowStrength").set(shadows);
        shader.safeGetUniform("ShadowTaps").set((float) tier.shadowTaps());
        shader.safeGetUniform("Toon").set(tier.toon() ? 1.0F : 0.0F);
        shader.safeGetUniform("ToonPixel").set(toonPixel);
        shader.safeGetUniform("VolumeTexel").set(tier.resolution() < 1.0F ? 1.0F / volumeTarget.width : 0.0F,
                tier.resolution() < 1.0F ? 1.0F / volumeTarget.height : 0.0F);
        shader.safeGetUniform("DustTexel").set(tier.dustResolution() < 1.0F ? 1.0F / dustFront.width : 0.0F,
                tier.dustResolution() < 1.0F ? 1.0F / dustFront.height : 0.0F);

        eye(shader, blast, age, rel, camera, burstScreen, fire.fireball() * s, fire.pos(), fire.radius(),
                fire.luminance(), tier.toon());
        shader.safeGetUniform("Aberration").set(NukeCamera.jolt);

        Vector3f sunScreen = project(viewProj, new Vec3(light.dir().x() * 1000.0D, light.dir().y() * 1000.0D,
                light.dir().z() * 1000.0D));
        Vec3 cloudCentre = rel.add(0.0D, fire.rise() * s, 0.0D).normalize();
        double toSun = cloudCentre.x * light.dir().x() + cloudCentre.y * light.dir().y() + cloudCentre.z * light.dir().z();
        float shafts = (float) (light.day() * smoothstep(Math.cos(Math.toRadians(40.0D)), Math.cos(Math.toRadians(6.0D)), toSun)
                * smoothstep(2.0D, 10.0D, tau));
        shader.safeGetUniform("SunScreen").set(sunScreen.x(), sunScreen.y(), sunScreen.z() > 0.0F ? 1.0F : 0.0F);
        shader.safeGetUniform("GodRays").set(tier.raySamples() > 0 ? shafts : 0.0F);
        shader.safeGetUniform("RaySamples").set((float) tier.raySamples());
        float[] strengths = tier.toon() ? TOON_BLOOM : BLOOM;
        float[] bloom = new float[BLOOM.length];
        for (int i = 0; i < tier.bloomLevels(); i++) {
            bloom[i] = strengths[i];
        }
        shader.safeGetUniform("BloomStrength").set(bloom[0], bloom[1], bloom[2], bloom[3]);

        setSamplers(shader);
        drawScreenQuad(shader);
    }

    private static void eye(ShaderInstance shader, NukeClient.Blast blast, double age, Vec3 rel, Camera camera,
            Vector3f burstScreen, double fireballRadius, Vec3 fire, double fireRadius, double fireLuminance,
            boolean toon) {
        double distance = Math.max(rel.length(), 1.0D);
        Vector3f look = camera.getLookVector();
        double facing = (look.x() * rel.x + look.y() * rel.y + look.z() * rel.z) / distance;
        double view = 0.3D + 0.7D * smoothstep(-0.4D, 0.85D, facing);
        double reach = 1.0D / (1.0D + Math.pow(distance / (320.0D * blast.scale), 1.3D));
        double flash = NukeClient.flash(age) * view * reach;
        blast.flashSeen = (float) Math.max(blast.flashSeen, flash);
        float early = (float) smoothstep(0.03D, 0.12D, age);
        double spike = Math.exp(-Math.max(age, 0.0D) / 0.22D) * view * reach;
        shader.safeGetUniform("FlashColour").set(Mth.lerp(early, 0.82F, 1.0F), Mth.lerp(early, 0.86F, 0.94F),
                Mth.lerp(early, 1.0F, 0.84F));
        if (toon) {
            shader.safeGetUniform("Flash").set((float) (flash * 3.4D));
            double adapt = blast.flashSeen * smoothstep(0.0D, 0.25D, age) * Math.exp(-Math.max(age - 0.4D, 0.0D) / 3.2D);
            shader.safeGetUniform("Exposure").set((float) (1.0D / (1.0D + 1.4D * adapt)));
            blast.adapt = 0.0D;
            blast.adaptNanos = 0L;
        } else {
            shader.safeGetUniform("Flash").set((float) (flash * 0.5D + spike * 3.2D));
            adapt(shader, blast, view, fire, fireRadius, fireLuminance);
        }
        afterimage(shader, blast, age, burstScreen, fireballRadius, distance);
    }

    private static void adapt(ShaderInstance shader, NukeClient.Blast blast, double view, Vec3 fire, double fireRadius,
            double fireLuminance) {
        double r2 = fireRadius * fireRadius;
        double illuminance = fireLuminance * r2 / (fire.lengthSqr() + r2);
        double halfFov = Math.tan(Math.toRadians(Minecraft.getInstance().options.fov().get()) * 0.5D);
        double coverage = Math.min(1.0D, r2 / (fire.lengthSqr() + r2) / (halfFov * halfFov) * 0.45D);
        double target = view * (coverage * fireLuminance * 1.6D + illuminance * 1.0D);
        long nanos = System.nanoTime();
        double dt = blast.adaptNanos == 0L ? 0.0D : Math.min((nanos - blast.adaptNanos) / 1.0e9D, 0.25D);
        blast.adaptNanos = nanos;
        double rate = target > blast.adapt ? 0.3D : 2.2D;
        blast.adapt += (target - blast.adapt) * (1.0D - Math.exp(-dt / rate));
        shader.safeGetUniform("Exposure").set((float) (1.0D / (1.0D + blast.adapt)));
    }

    private static void afterimage(ShaderInstance shader, NukeClient.Blast blast, double age, Vector3f burstScreen,
            double fireballRadius, double distance) {
        if (!blast.afterimageCaptured && age > 0.28D) {
            blast.afterimageCaptured = true;
            boolean onScreen = burstScreen.z() > 0.0F && burstScreen.x() > -0.1F && burstScreen.x() < 1.1F
                    && burstScreen.y() > -0.1F && burstScreen.y() < 1.1F;
            if (onScreen && blast.flashSeen > 0.35F) {
                blast.afterimageU = burstScreen.x();
                blast.afterimageV = burstScreen.y();
                double angular = fireballRadius / distance;
                float fov = (float) Math.toRadians(Minecraft.getInstance().options.fov().get());
                blast.afterimageSize = (float) Mth.clamp(angular / Math.tan(fov * 0.5D) * 0.8D, 0.025D, 0.35D);
                blast.afterimagePeak = Math.min(1.0F, blast.flashSeen);
            }
        }
        float afterimage = 0.0F;
        if (blast.afterimagePeak > 0.0F) {
            afterimage = (float) (blast.afterimagePeak * smoothstep(0.3D, 1.2D, age) * Math.exp(-Math.max(age - 1.2D, 0.0D) / 5.5D));
        }
        shader.safeGetUniform("Afterimage").set(blast.afterimageU, blast.afterimageV, afterimage, blast.afterimageSize);
    }

    private static Vector3f project(Matrix4f viewProj, Vec3 rel) {
        Vector4f clip = new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1.0F).mul(viewProj);
        if (Math.abs(clip.w()) < 1e-6F) {
            return new Vector3f(0.5F, 0.5F, -1.0F);
        }
        return new Vector3f(clip.x() / clip.w() * 0.5F + 0.5F, clip.y() / clip.w() * 0.5F + 0.5F, clip.w());
    }

    private static Light light(ClientLevel level, Vec3 cam, float partialTick) {
        float angle = level.getTimeOfDay(partialTick) * Mth.TWO_PI;
        Vector3f sun = new Vector3f(-Mth.sin(angle), Mth.cos(angle), 0.0F);
        float elevation = sun.y();
        float rain = level.getRainLevel(partialTick) * 0.55F + level.getThunderLevel(partialTick) * 0.3F;
        float day = smoothstep(-0.08F, 0.14F, elevation);
        Vector3f dir;
        Vector3f colour;
        if (elevation > -0.22F) {
            float high = smoothstep(0.0F, 0.45F, elevation);
            float twilight = smoothstep(-0.22F, 0.0F, elevation) * (1.0F - day);
            dir = new Vector3f(sun.x(), Math.max(sun.y(), 0.02F), sun.z()).normalize();
            colour = new Vector3f(Mth.lerp(high, 1.2F, 1.4F), Mth.lerp(high, 0.6F, 1.35F), Mth.lerp(high, 0.3F, 1.27F))
                    .mul(day).add(new Vector3f(0.95F, 0.32F, 0.2F).mul(twilight * 0.8F)).mul(1.0F - rain);
        } else {
            dir = new Vector3f(sun).negate();
            float moon = smoothstep(0.0F, 0.3F, dir.y());
            colour = new Vector3f(0.07F, 0.085F, 0.13F).mul(moon * (1.0F - rain * 0.8F));
        }
        Vec3 sky = level.getSkyColor(cam, partialTick);
        float[] fog = RenderSystem.getShaderFogColor();
        Vector3f skyLinear = new Vector3f(linear((float) sky.x), linear((float) sky.y), linear((float) sky.z))
                .mul(0.95F).add(0.01F, 0.012F, 0.02F);
        Vector3f haze = new Vector3f(linear(fog[0]), linear(fog[1]), linear(fog[2])).mul(0.4F)
                .add(new Vector3f(skyLinear).mul(0.75F));
        return new Light(dir, colour, skyLinear, haze, day * (1.0F - rain));
    }

    private static float linear(float srgb) {
        return (float) Math.pow(Math.max(srgb, 0.0F), 2.2D);
    }

    private static void bindVolumes(int noise, int light) {
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + NOISE_UNIT);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, noise);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0 + LIGHT_UNIT);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, light);
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
    }

    private static void setSamplers(ShaderInstance shader) {
        shader.apply();
        int[] locations = SAMPLER_LOCATIONS.computeIfAbsent(shader.getId(), id -> new int[] {
                Uniform.glGetUniformLocation(id, "NoiseVol"), Uniform.glGetUniformLocation(id, "LightVol") });
        if (locations[0] >= 0) {
            Uniform.uploadInteger(locations[0], NOISE_UNIT);
        }
        if (locations[1] >= 0) {
            Uniform.uploadInteger(locations[1], LIGHT_UNIT);
        }
    }

    private static void drawScreenQuad(ShaderInstance shader) {
        screenQuad.bind();
        screenQuad.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
        VertexBuffer.unbind();
    }

    private static void restoreState() {
        for (int i = 0; i < 10; i++) {
            RenderSystem.setShaderTexture(i, 0);
        }
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }

    private static void ensureResources(RenderTarget main, Tier tier) {
        int width = main.width;
        int height = main.height;
        int volumeWidth = Math.max(1, Math.round(width * tier.resolution()));
        int volumeHeight = Math.max(1, Math.round(height * tier.resolution()));
        boolean wantNear = tier.nearResolution() < tier.resolution();
        int nearWidth = Math.max(1, Math.round(width * tier.nearResolution()));
        int nearHeight = Math.max(1, Math.round(height * tier.nearResolution()));
        int dustSlack = tier.toon() ? 2 : 0;
        int dustWidth = Math.max(1, Math.round(width * tier.dustResolution())) + dustSlack;
        if (sceneCopy == null || sceneCopy.width != width || sceneCopy.height != height
                || volumeFar.width != volumeWidth || volumeFar.height != volumeHeight
                || (wantNear ? volumeNear == null || volumeNear.width != nearWidth || volumeNear.height != nearHeight
                        : volumeNear != null)
                || dustFront.width != dustWidth) {
            releaseTargets();
            sceneCopy = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            sceneCopy.setFilterMode(GL11.GL_LINEAR);
            sceneDepth = new FloatTarget(width, height, GL_R32F, GL_RED);
            sceneDepth.setFilterMode(GL11.GL_NEAREST);
            volumeFar = new FloatTarget(volumeWidth, volumeHeight);
            volumeNear = wantNear ? new FloatTarget(nearWidth, nearHeight) : null;
            volumeTarget = volumeFar;
            int dustHeight = Math.max(1, Math.round(height * tier.dustResolution())) + dustSlack;
            dustFront = new FloatTarget(dustWidth, dustHeight);
            dustBack = new FloatTarget(dustWidth, dustHeight);
            int w = volumeWidth;
            int h = volumeHeight;
            for (int i = 0; i < BLOOM_A.length; i++) {
                w = Math.max(1, w / 2);
                h = Math.max(1, h / 2);
                BLOOM_A[i] = new FloatTarget(w, h);
                BLOOM_B[i] = new FloatTarget(w, h);
            }
        }
        if (tier.toon() ? lightGrid != 0
                : gridX != tier.gridX() || gridY != tier.gridY() || gridZ != tier.gridZ()) {
            releaseGrid();
        }
        if (!tier.toon() && lightGrid == 0) {
            gridX = tier.gridX();
            gridY = tier.gridY();
            gridZ = tier.gridZ();
            lightGrid = GlStateManager._genTexture();
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, lightGrid);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_WRAP_R, GL12.GL_CLAMP_TO_EDGE);
            GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL_RGBA16F, gridX, gridY, gridZ, 0, GL11.GL_RGBA, GL_FLOAT,
                    (java.nio.ByteBuffer) null);
            GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
            lightFramebuffer = GlStateManager.glGenFramebuffers();
        }
        if (cube == null) {
            cube = buildCube();
        }
        if (screenQuad == null) {
            screenQuad = buildScreenQuad();
        }
    }

    private static final class FloatTarget extends TextureTarget {

        private boolean ready;
        private int internalFormat;
        private int format;

        FloatTarget(int width, int height) {
            this(width, height, GL_RGBA16F, GL11.GL_RGBA);
        }

        FloatTarget(int width, int height, int internalFormat, int format) {
            super(width, height, false, Minecraft.ON_OSX);
            this.internalFormat = internalFormat;
            this.format = format;
            ready = true;
            specifyColour(width, height);
            setFilterMode(GL11.GL_LINEAR);
        }

        @Override
        public void createBuffers(int width, int height, boolean clearError) {
            super.createBuffers(width, height, clearError);
            if (ready) {
                specifyColour(width, height);
            }
        }

        private void specifyColour(int width, int height) {
            GlStateManager._bindTexture(getColorTextureId());
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, GL_FLOAT, null);
            GlStateManager._bindTexture(0);
            checkStatus();
            clear(Minecraft.ON_OSX);
        }
    }

    static void releaseTargets() {
        if (sceneCopy != null) {
            sceneCopy.destroyBuffers();
        }
        if (volumeFar != null) {
            volumeFar.destroyBuffers();
        }
        if (volumeNear != null) {
            volumeNear.destroyBuffers();
        }
        if (sceneDepth != null) {
            sceneDepth.destroyBuffers();
        }
        if (dustFront != null) {
            dustFront.destroyBuffers();
            dustBack.destroyBuffers();
        }
        for (int i = 0; i < BLOOM_A.length; i++) {
            if (BLOOM_A[i] != null) {
                BLOOM_A[i].destroyBuffers();
                BLOOM_B[i].destroyBuffers();
            }
            BLOOM_A[i] = null;
            BLOOM_B[i] = null;
        }
        sceneCopy = null;
        sceneDepth = null;
        volumeTarget = null;
        volumeFar = null;
        volumeNear = null;
        VolumeBudget.reset();
        dustFront = null;
        dustBack = null;
        releaseGrid();
        idleFrames = 0;
    }

    private static void releaseGrid() {
        lastBake = null;
        if (lightGrid != 0) {
            GlStateManager._deleteTexture(lightGrid);
            GlStateManager._glDeleteFramebuffers(lightFramebuffer);
            lightGrid = 0;
            lightFramebuffer = 0;
        }
        gridX = 0;
        gridY = 0;
        gridZ = 0;
    }

    private static VertexBuffer buildCube() {
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (int axis = 0; axis < 3; axis++) {
            for (int sign = -1; sign <= 1; sign += 2) {
                int u = (axis + 1) % 3;
                int v = (axis + 2) % 3;
                float[][] corners = { { -1, -1 }, { 1, -1 }, { 1, 1 }, { -1, 1 } };
                for (int i = 0; i < 4; i++) {
                    float[] corner = corners[sign > 0 ? i : 3 - i];
                    float[] p = new float[3];
                    p[axis] = sign;
                    p[u] = corner[0];
                    p[v] = corner[1];
                    builder.addVertex(p[0], p[1], p[2]);
                }
            }
        }
        return upload(builder);
    }

    static VertexBuffer buildScreenQuad() {
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        builder.addVertex(-1.0F, -1.0F, 0.0F);
        builder.addVertex(1.0F, -1.0F, 0.0F);
        builder.addVertex(1.0F, 1.0F, 0.0F);
        builder.addVertex(-1.0F, 1.0F, 0.0F);
        return upload(builder);
    }

    private static VertexBuffer upload(BufferBuilder builder) {
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(builder.buildOrThrow());
        VertexBuffer.unbind();
        return buffer;
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = Math.max(0.0D, Math.min(1.0D, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0D - 2.0D * t);
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Math.max(0.0F, Math.min(1.0F, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0F - 2.0F * t);
    }
}
