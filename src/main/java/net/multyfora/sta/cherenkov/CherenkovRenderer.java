package net.multyfora.sta.cherenkov;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import org.joml.Matrix3f;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.simibubi.create.foundation.fluid.SmartFluidTank;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaClientConfig;
import net.multyfora.sta.StaTextureUpload;
import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.particle.BurstRenderTypes;
import net.multyfora.sta.reactor.ReactorCore;
import net.multyfora.sta.vat.SteelVatBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@OnlyIn(Dist.CLIENT)
public final class CherenkovRenderer {

    private static final float OUTER_RADIUS = 4.5F;
    private static final float CORE_RADIUS = 1.7F;
    private static final double BASE_VIEW_DISTANCE = 112.0D;
    private static final float BLOOM_NEAR = 0.35F;
    private static final float BLOOM_WIDE = 0.3F;
    private static final float BLOOM_ATMOSPHERE = 0.3F;
    private static final int GL_RGBA16F = 0x881A;
    private static final int GL_RGBA = 0x1908;
    private static final int GL_R32F = 0x822E;
    private static final int GL_RED = 0x1903;
    private static final int GL_FLOAT = 0x1406;
    private static final int IDLE_FRAMES_BEFORE_RELEASE = 600;
    private static final int GL_RGBA32F = 0x8814;
    private static final int VESSEL_NONE = 0;
    private static final int VESSEL_DEMO = 1;
    private static final int VESSEL_REACTOR = 2;
    private static final float REACTOR_LIGHT_REACH = 1.8F;
    private static final double REACTOR_FLUX_NEAR = 0.65D;
    private static final double REACTOR_FLUX_NEAR_REACH = 0.7D;
    private static final double REACTOR_FLUX_FAR_REACH = 2.4D;
    private static final int REACTOR_LIGHT_INTERVAL = 20;
    private static final float NO_IGNITION = 1000.0F;
    private static final float MAX_SHOWN_DENSITY = 1.0F;

    private record VesselShape(Vector3f min, Vector3f max, float surfaceY, boolean hasFluid, float outerRadius,
            float columnLength, float plumeHeight, AABB bounds) {
    }

    private record Tier(int divisor, int minSteps, int maxSteps, float pixelsPerStep, int maxRendered,
            boolean halfBloom, int detail, int tracks, int motes, int columnSteps, int plumeSteps, int octaves) {
    }

    private static final Tier LOW = new Tier(4, 10, 20, 3.0F, 4, false, 0, 0, 0, 10, 10, 2);
    private static final Tier MEDIUM = new Tier(2, 20, 48, 3.0F, 6, true, 1, 6, 28, 24, 24, 3);
    private static final Tier HIGH = new Tier(1, 32, 96, 3.5F, 8, true, 2, 10, 56, 40, 40, 3);
    private static final Tier CINEMATIC = new Tier(1, 48, 128, 2.5F, 8, true, 3, 10, 80, 64, 64, 4);

    private static Tier tier() {
        return switch (StaClientConfig.quality()) {
            case LOW -> LOW;
            case MEDIUM -> MEDIUM;
            case HIGH -> HIGH;
            case CINEMATIC -> CINEMATIC;
        };
    }

    private record ReactorShape(int radius, int bevel, int height, float surfaceY, boolean hasFluid, float coreBottom,
            float coreTop, float plumeHeight, int texture, int lightTexture, Vector3f lightOrigin,
            Vector3f lightSize, AABB bounds) {
    }

    private record Visible(@Nullable CherenkovClient.Glow glow, @Nullable CherenkovClient.Reactor reactor,
            Vector3f centre, float distance, float intensity, Vector3f proxyMin, Vector3f proxyMax,
            @Nullable VesselShape vessel, @Nullable ReactorShape reactorShape, Matrix3f frame) {
    }

    private static final Matrix3f WORLD_FRAME = new Matrix3f();

    @Nullable
    private static ShaderInstance volumeShader;
    @Nullable
    private static ShaderInstance blurShader;
    @Nullable
    private static ShaderInstance compositeShader;
    @Nullable
    private static ShaderInstance depthShader;

    @Nullable
    private static VertexBuffer cube;
    @Nullable
    private static VertexBuffer screenQuad;

    @Nullable
    private static TextureTarget depthCopy;
    private static boolean depthCopied;
    @Nullable
    private static TextureTarget glowTarget;
    @Nullable
    private static TextureTarget halfA;
    @Nullable
    private static TextureTarget halfB;
    @Nullable
    private static TextureTarget quarterA;
    @Nullable
    private static TextureTarget quarterB;
    @Nullable
    private static TextureTarget eighthA;
    @Nullable
    private static TextureTarget eighthB;

    private static final List<Visible> VISIBLE = new ArrayList<>();
    private static int idleFrames;
    @Nullable
    private static Tier targetTier;

    private CherenkovRenderer() {
    }

    public static void onRegisterShaders(RegisterShadersEvent event) {
        volumeShader = null;
        blurShader = null;
        compositeShader = null;
        depthShader = null;
        load(event, "sta_cherenkov", loaded -> volumeShader = loaded);
        load(event, "sta_cherenkov_depth", loaded -> depthShader = loaded);
        load(event, "sta_cherenkov_blur", loaded -> blurShader = loaded);
        load(event, "sta_cherenkov_composite", loaded -> compositeShader = loaded);
    }

    private static void load(RegisterShadersEvent event, String name, Consumer<ShaderInstance> onLoaded) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, name),
                    DefaultVertexFormat.POSITION), onLoaded);
        } catch (IOException | RuntimeException e) {
            SplittheAtom.LOGGER.warn("Failed to load the {} shader, Cherenkov glows will not be drawn", name, e);
        }
    }

    public static void onRenderStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        boolean copyStage = stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES;
        if (!copyStage && stage != RenderLevelStageEvent.Stage.AFTER_PARTICLES
                && stage != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        boolean shaderPack = BurstRenderTypes.isExternalShaderPackActive();
        if (!copyStage && (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) != shaderPack) {
            return;
        }
        if (CherenkovClient.isEmpty()) {
            if (glowTarget != null && ++idleFrames > IDLE_FRAMES_BEFORE_RELEASE) {
                releaseTargets();
            }
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            CherenkovClient.clear();
            return;
        }
        if (volumeShader == null || blurShader == null || compositeShader == null || depthShader == null) {
            return;
        }
        RenderTarget main = mc.getMainRenderTarget();
        if (main.width <= 0 || main.height <= 0) {
            return;
        }
        Tier tier = tier();
        ensureResources(main.width, main.height, tier);
        idleFrames = 0;
        int framebuffer = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);

        if (copyStage) {
            copyOpaqueDepth(main, framebuffer);
            return;
        }
        if (!depthCopied) {
            return;
        }
        depthCopied = false;
        if (shaderPack) {
            for (int unit = 0; unit < 4; unit++) {
                GL33.glBindSampler(unit, 0);
            }
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = CherenkovClient.frameTime(level, partialTick);
        CherenkovClient.prune(level, now);
        collectVisible(event, level, event.getCamera().getPosition(), now, tier);
        if (VISIBLE.isEmpty()) {
            return;
        }

        drawGlows(main, event.getModelViewMatrix(), event.getProjectionMatrix(), event.getCamera().getLookVector(),
                now, tier);
        drawBloom(tier);
        composite(main, framebuffer, tier);
        restoreState();
    }

    private static void copyOpaqueDepth(RenderTarget main, int framebuffer) {
        depthCopy.bindWrite(true);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(() -> depthShader);
        RenderSystem.setShaderTexture(0, main.getDepthTextureId());
        drawScreenQuad(depthShader);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        RenderSystem.viewport(0, 0, main.width, main.height);
        restoreState();
        depthCopied = true;
    }

    private static void collectVisible(RenderLevelStageEvent event, ClientLevel level, Vec3 cam, double now,
            Tier tier) {
        VISIBLE.clear();
        for (CherenkovClient.Glow glow : CherenkovClient.glows()) {
            float envelope = glow.envelope(now);
            if (envelope <= 0.002F) {
                continue;
            }
            VesselShape vessel = vesselShape(level, glow);
            double extent = OUTER_RADIUS * glow.scale * 1.02D;
            AABB local = vessel != null ? vessel.bounds() : new AABB(glow.x - extent, glow.y - extent,
                    glow.z - extent, glow.x + extent, glow.y + extent, glow.z + extent);
            Placement placement = place(level, new Vec3(glow.x, glow.y, glow.z), cam, local);
            AABB bounds = placement.bounds();
            double dx = glow.x - placement.eye().x;
            double dy = glow.y - placement.eye().y;
            double dz = glow.z - placement.eye().z;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double maxDistance = BASE_VIEW_DISTANCE + 24.0D * glow.scale + bounds.getSize();
            if (distance > maxDistance || !event.getFrustum().isVisible(bounds)) {
                continue;
            }
            float distanceFade = 1.0F - smoothstep((float) (maxDistance * 0.75D), (float) maxDistance, (float) distance);
            float inside = 0.5F + 0.5F * smoothstep(0.8F, 3.0F, (float) (distance / glow.scale));
            VISIBLE.add(new Visible(glow, null, new Vector3f((float) dx, (float) dy, (float) dz), (float) distance,
                    envelope * distanceFade * inside,
                    new Vector3f((float) (bounds.minX - cam.x), (float) (bounds.minY - cam.y), (float) (bounds.minZ - cam.z)),
                    new Vector3f((float) (bounds.maxX - cam.x), (float) (bounds.maxY - cam.y), (float) (bounds.maxZ - cam.z)),
                    vessel, null, placement.frame()));
        }
        for (CherenkovClient.Reactor reactor : CherenkovClient.reactors()) {
            if (reactor.shown <= 0.002F) {
                continue;
            }
            ReactorShape shape = reactorShape(level, reactor);
            if (shape == null) {
                continue;
            }
            BlockPos floor = reactor.shape.center();
            Placement placement = place(level, Vec3.atCenterOf(floor), cam, shape.bounds());
            Vec3 eye = placement.eye();
            Matrix3f frame = placement.frame();
            AABB bounds = placement.bounds();
            double dx = floor.getX() + 0.5D - eye.x;
            double dy = floor.getY() + 1.0D - eye.y;
            double dz = floor.getZ() + 0.5D - eye.z;
            double distance = Math.sqrt(bounds.distanceToSqr(cam));
            double maxDistance = BASE_VIEW_DISTANCE + bounds.getSize();
            if (distance > maxDistance || !event.getFrustum().isVisible(bounds)) {
                continue;
            }
            float distanceFade = 1.0F - smoothstep((float) (maxDistance * 0.75D), (float) maxDistance, (float) distance);
            VISIBLE.add(new Visible(null, reactor, new Vector3f((float) dx, (float) dy, (float) dz), (float) distance,
                    reactor.shown * distanceFade,
                    new Vector3f((float) (bounds.minX - cam.x), (float) (bounds.minY - cam.y), (float) (bounds.minZ - cam.z)),
                    new Vector3f((float) (bounds.maxX - cam.x), (float) (bounds.maxY - cam.y), (float) (bounds.maxZ - cam.z)),
                    null, shape, frame));
        }
        if (VISIBLE.size() > tier.maxRendered()) {
            VISIBLE.sort((a, b) -> Float.compare(a.distance(), b.distance()));
            VISIBLE.subList(tier.maxRendered(), VISIBLE.size()).clear();
        }
    }

    private record Placement(Vec3 eye, Matrix3f frame, AABB bounds) {
    }

    private static Placement place(ClientLevel level, Vec3 anchor, Vec3 cam, AABB bounds) {
        Matrix4d toWorld = SableCompat.renderMatrix(level, anchor);
        if (toWorld == null) {
            return new Placement(cam, WORLD_FRAME, bounds);
        }
        Matrix4d toLocal = new Matrix4d(toWorld).invertAffine();
        Vector3d eye = toLocal.transformPosition(new Vector3d(cam.x, cam.y, cam.z));
        return new Placement(new Vec3(eye.x, eye.y, eye.z), new Matrix3f(new Matrix4f(toLocal)),
                transformed(toWorld, bounds));
    }

    private static AABB transformed(Matrix4d toWorld, AABB box) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        Vector3d corner = new Vector3d();
        for (int i = 0; i < 8; i++) {
            toWorld.transformPosition(corner.set((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY,
                    (i & 4) == 0 ? box.minZ : box.maxZ));
            minX = Math.min(minX, corner.x);
            minY = Math.min(minY, corner.y);
            minZ = Math.min(minZ, corner.z);
            maxX = Math.max(maxX, corner.x);
            maxY = Math.max(maxY, corner.y);
            maxZ = Math.max(maxZ, corner.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    @Nullable
    private static ReactorShape reactorShape(ClientLevel level, CherenkovClient.Reactor reactor) {
        BlockPos origin = reactor.shape.center();
        if (!level.isLoaded(origin) || !(level.getBlockEntity(origin) instanceof SteelVatBlockEntity vat)
                || !vat.isController() || reactor.core.columns().isEmpty()) {
            return null;
        }
        int radius = reactor.shape.radius();
        int height = reactor.shape.height();
        SmartFluidTank tank = vat.getTank();
        float fill = vat.fill();
        boolean hasFluid = !tank.getFluid().isEmpty() && fill > 0.002F;
        float surface = fill * (height - 1);

        float bottom = Float.MAX_VALUE;
        float top = 0.0F;
        for (ReactorCore.Column column : reactor.core.columns()) {
            bottom = Math.min(bottom, column.bottom());
            top = Math.max(top, column.top());
        }

        float plume = Math.max(3.0F, (2 * radius + 1) * 1.1F);
        float coreTop = Math.min(top, surface);
        ReactorLightField light = reactorLight(level, reactor, surface, bottom, coreTop);
        int texture = reactorTexture(reactor);
        BlockPos lightOrigin = light.origin;
        AABB bounds = new AABB(lightOrigin.getX(), lightOrigin.getY(), lightOrigin.getZ(),
                lightOrigin.getX() + light.sizeX, lightOrigin.getY() + light.sizeY, lightOrigin.getZ() + light.sizeZ);
        return new ReactorShape(radius, reactor.shape.bevel(), height, surface, hasFluid, bottom, coreTop, plume, texture,
                reactor.lightTexture,
                new Vector3f(lightOrigin.getX() - origin.getX() - 0.5F, lightOrigin.getY() - origin.getY() - 1.0F,
                        lightOrigin.getZ() - origin.getZ() - 0.5F),
                new Vector3f(light.sizeX, light.sizeY, light.sizeZ), bounds);
    }

    private static double coreProfile(double y, float bottom, float top) {
        double below = Math.max(bottom - y, 0.0D);
        double above = Math.max(y - top, 0.0D);
        return Math.exp(-below * 1.8D - above / REACTOR_LIGHT_REACH);
    }

    private static ReactorLightField reactorLight(ClientLevel level, CherenkovClient.Reactor reactor, float surface,
            float bottom, float top) {
        long now = level.getGameTime();
        if (reactor.light != null && reactor.lightTexture != 0 && !reactor.textureStale
                && now - reactor.lightTick < REACTOR_LIGHT_INTERVAL && now >= reactor.lightTick) {
            return reactor.light;
        }
        ReactorLightField light = ReactorLightField.compute(level, reactor.shape, fluxGrid(reactor), surface,
                (bottom + top) * 0.5D, y -> coreProfile(y, bottom, top));
        reactor.light = light;
        reactor.lightTick = now;

        int width = light.sizeX * light.sizeY;
        float[] atlas = new float[width * light.sizeZ];
        for (int y = 0; y < light.sizeY; y++) {
            for (int z = 0; z < light.sizeZ; z++) {
                for (int x = 0; x < light.sizeX; x++) {
                    atlas[z * width + y * light.sizeX + x] = light.values[(y * light.sizeZ + z) * light.sizeX + x];
                }
            }
        }
        if (reactor.lightTexture == 0) {
            reactor.lightTexture = GlStateManager._genTexture();
        }
        upload(reactor.lightTexture, width, light.sizeZ, GL_R32F, GL_RED, atlas);
        return light;
    }

    private static float[] fluxGrid(CherenkovClient.Reactor reactor) {
        int radius = reactor.shape.radius();
        int span = 2 * radius + 1;
        float[] grid = new float[span * span];
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                double flux = 0.0D;
                for (ReactorCore.Column column : reactor.core.columns()) {
                    double ox = column.dx() - dx;
                    double oz = column.dz() - dz;
                    double distance = Math.sqrt(ox * ox + oz * oz);
                    flux = Math.max(flux, shownDensity(column) * (REACTOR_FLUX_NEAR
                            * Math.exp(-distance / REACTOR_FLUX_NEAR_REACH)
                            + (1.0D - REACTOR_FLUX_NEAR) * Math.exp(-distance / REACTOR_FLUX_FAR_REACH)));
                }
                grid[(dz + radius) * span + dx + radius] = (float) (1.0D - Math.exp(-0.5D * flux));
            }
        }
        return grid;
    }

    private static float shownDensity(ReactorCore.Column column) {
        return Math.min(column.density(), MAX_SHOWN_DENSITY);
    }

    private static void upload(int texture, int width, int height, int internalFormat, int format, float[] texels) {
        FloatBuffer buffer = BufferUtils.createFloatBuffer(texels.length);
        buffer.put(texels).flip();
        GlStateManager._bindTexture(texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL30.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL30.GL_CLAMP_TO_EDGE);
        StaTextureUpload.withTightUnpack(() -> GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height,
                0, format, GL_FLOAT, buffer));
        GlStateManager._bindTexture(0);
    }

    private static int reactorTexture(CherenkovClient.Reactor reactor) {
        if (reactor.texture != 0 && !reactor.textureStale) {
            return reactor.texture;
        }
        int radius = reactor.shape.radius();
        int span = 2 * radius + 1;
        float[] texels = new float[span * span * 4];
        float[] flux = fluxGrid(reactor);
        for (int i = 0; i < flux.length; i++) {
            texels[i * 4] = flux[i];
        }
        for (ReactorCore.Column column : reactor.core.columns()) {
            int index = ((column.dz() + radius) * span + column.dx() + radius) * 4;
            texels[index + 1] = shownDensity(column);
            texels[index + 2] = column.bottom();
            texels[index + 3] = column.top();
        }

        if (reactor.texture == 0) {
            reactor.texture = GlStateManager._genTexture();
        }
        upload(reactor.texture, span, span, GL_RGBA32F, GL_RGBA, texels);
        reactor.textureStale = false;
        return reactor.texture;
    }

    static void releaseReactor(CherenkovClient.Reactor reactor) {
        if (reactor.texture != 0) {
            GlStateManager._deleteTexture(reactor.texture);
            reactor.texture = 0;
        }
        if (reactor.lightTexture != 0) {
            GlStateManager._deleteTexture(reactor.lightTexture);
            reactor.lightTexture = 0;
        }
        reactor.light = null;
        reactor.textureStale = true;
    }

    @Nullable
    private static VesselShape vesselShape(ClientLevel level, CherenkovClient.Glow glow) {
        BlockPos origin = glow.vessel;
        if (origin == null || !level.isLoaded(origin)
                || !(level.getBlockEntity(origin) instanceof SteelVatBlockEntity vat) || !vat.isController()) {
            return null;
        }
        int radius = vat.getRadius();
        int span = 2 * radius + 1;
        int height = vat.getHeight();
        if (radius < 1 || height < 2) {
            return null;
        }
        SmartFluidTank tank = vat.getTank();
        float fill = tank.getCapacity() <= 0 ? 0.0F : Math.min(1.0F, tank.getFluidAmount() / (float) tank.getCapacity());
        boolean hasFluid = !tank.getFluid().isEmpty() && fill > 0.002F;

        float scale = glow.scale;
        double minX = origin.getX() - radius;
        double minY = origin.getY() + 1;
        double minZ = origin.getZ() - radius;
        double maxX = origin.getX() + radius + 1;
        double maxY = origin.getY() + height;
        double maxZ = origin.getZ() + radius + 1;
        double surface = minY + fill * (height - 1);

        double reach = 0.0D;
        for (int i = 0; i < 8; i++) {
            double cx = ((i & 1) == 0 ? minX : maxX) - glow.x;
            double cy = ((i & 2) == 0 ? minY : maxY) - glow.y;
            double cz = ((i & 4) == 0 ? minZ : maxZ) - glow.z;
            reach = Math.max(reach, Math.sqrt(cx * cx + cy * cy + cz * cz));
        }
        double plume = Math.max(3.0D, span * 1.1D);
        double margin = plume * 0.45D + 0.6D * scale + 1.5D;
        AABB bounds = new AABB(minX - margin, origin.getY() - 0.5D, minZ - margin,
                maxX + margin, maxY + plume + 1.0D, maxZ + margin);

        return new VesselShape(
                new Vector3f((float) ((minX - glow.x) / scale), (float) ((minY - glow.y) / scale),
                        (float) ((minZ - glow.z) / scale)),
                new Vector3f((float) ((maxX - glow.x) / scale), (float) ((maxY - glow.y) / scale),
                        (float) ((maxZ - glow.z) / scale)),
                (float) ((surface - glow.y) / scale), hasFluid,
                (float) (reach / scale + 0.5D),
                (float) (Math.max(2.5D, (height - 1) * 0.5D) / scale),
                (float) (plume / scale), bounds);
    }

    private static void drawGlows(RenderTarget main, Matrix4f modelView, Matrix4f projection, Vector3f forward,
            double now, Tier tier) {
        glowTarget.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        glowTarget.clear(Minecraft.ON_OSX);
        glowTarget.bindWrite(true);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableCull();
        GL11.glCullFace(GL11.GL_FRONT);

        RenderSystem.setShader(() -> volumeShader);
        RenderSystem.setShaderTexture(0, depthCopy.getColorTextureId());
        RenderSystem.setShaderTexture(1, main.getColorTextureId());

        float pixelAngle = 2.0F / (projection.m11() * glowTarget.height);
        volumeShader.safeGetUniform("TargetSize").set((float) glowTarget.width, (float) glowTarget.height);
        volumeShader.safeGetUniform("CamForward").set(forward.x(), forward.y(), forward.z());
        volumeShader.safeGetUniform("PixelAngle").set(pixelAngle);
        volumeShader.safeGetUniform("Detail").set(tier.detail());
        volumeShader.safeGetUniform("Tracks").set(tier.tracks());
        volumeShader.safeGetUniform("Motes").set(tier.motes());
        volumeShader.safeGetUniform("ColumnSteps").set(tier.columnSteps());
        volumeShader.safeGetUniform("PlumeSteps").set(tier.plumeSteps());
        volumeShader.safeGetUniform("Octaves").set(tier.octaves());

        for (Visible visible : VISIBLE) {
            if (visible.reactor() != null) {
                drawReactor(visible, now, tier);
                cube.bind();
                cube.drawWithShader(modelView, projection, volumeShader);
                continue;
            }
            CherenkovClient.Glow glow = visible.glow();
            float projectedCore = CORE_RADIUS * glow.scale / Math.max(visible.distance(), 0.5F) / pixelAngle;
            int steps = Math.round(Math.max(tier.minSteps(), Math.min(tier.maxSteps(),
                    projectedCore / tier.pixelsPerStep())));

            volumeShader.safeGetUniform("Center").set(visible.centre().x(), visible.centre().y(), visible.centre().z());
            volumeShader.safeGetUniform("Frame").set(visible.frame());
            volumeShader.safeGetUniform("ProxyMin").set(visible.proxyMin());
            volumeShader.safeGetUniform("ProxyMax").set(visible.proxyMax());
            volumeShader.safeGetUniform("Scale").set(glow.scale);
            volumeShader.safeGetUniform("Time").set(glow.age(now));
            volumeShader.safeGetUniform("Seed").set(glow.seed);
            volumeShader.safeGetUniform("Intensity").set(visible.intensity());
            volumeShader.safeGetUniform("Steps").set(steps);

            VesselShape vessel = visible.vessel();
            volumeShader.safeGetUniform("Vessel").set(vessel == null ? VESSEL_NONE : VESSEL_DEMO);
            if (vessel == null) {
                volumeShader.safeGetUniform("OuterRadius").set(OUTER_RADIUS);
                volumeShader.safeGetUniform("HasFluid").set(0);
            } else {
                volumeShader.safeGetUniform("OuterRadius").set(vessel.outerRadius());
                volumeShader.safeGetUniform("VesselMin").set(vessel.min());
                volumeShader.safeGetUniform("VesselMax").set(vessel.max());
                volumeShader.safeGetUniform("SurfaceY").set(vessel.surfaceY());
                volumeShader.safeGetUniform("HasFluid").set(vessel.hasFluid() ? 1 : 0);
                volumeShader.safeGetUniform("ColumnLength").set(vessel.columnLength());
                volumeShader.safeGetUniform("PlumeHeight").set(vessel.plumeHeight());
            }

            cube.bind();
            cube.drawWithShader(modelView, projection, volumeShader);
        }
        VertexBuffer.unbind();
        GL11.glCullFace(GL11.GL_BACK);
    }

    private static void drawReactor(Visible visible, double now, Tier tier) {
        CherenkovClient.Reactor reactor = visible.reactor();
        ReactorShape shape = visible.reactorShape();
        float radius = shape.radius();
        RenderSystem.setShaderTexture(2, shape.texture());
        RenderSystem.setShaderTexture(3, shape.lightTexture());
        volumeShader.safeGetUniform("LightOrigin").set(shape.lightOrigin());
        volumeShader.safeGetUniform("LightSize").set(shape.lightSize());
        volumeShader.safeGetUniform("Vessel").set(VESSEL_REACTOR);
        volumeShader.safeGetUniform("Center").set(visible.centre().x(), visible.centre().y(), visible.centre().z());
        volumeShader.safeGetUniform("Frame").set(visible.frame());
        volumeShader.safeGetUniform("ProxyMin").set(visible.proxyMin());
        volumeShader.safeGetUniform("ProxyMax").set(visible.proxyMax());
        volumeShader.safeGetUniform("Scale").set(1.0F);
        volumeShader.safeGetUniform("Time").set((float) (now / 20.0D % 3600.0D));
        volumeShader.safeGetUniform("Seed").set(reactor.seed);
        volumeShader.safeGetUniform("Intensity").set(visible.intensity());
        volumeShader.safeGetUniform("Steps").set(tier.maxSteps());
        volumeShader.safeGetUniform("OuterRadius").set(radius + 1.5F);
        volumeShader.safeGetUniform("VesselMin").set(-radius - 0.5F, 0.0F, -radius - 0.5F);
        volumeShader.safeGetUniform("VesselMax").set(radius + 0.5F, shape.height() - 1.0F, radius + 0.5F);
        volumeShader.safeGetUniform("SurfaceY").set(shape.surfaceY());
        volumeShader.safeGetUniform("HasFluid").set(shape.hasFluid() ? 1 : 0);
        volumeShader.safeGetUniform("ColumnLength").set(REACTOR_LIGHT_REACH);
        volumeShader.safeGetUniform("PlumeHeight").set(shape.plumeHeight());
        volumeShader.safeGetUniform("Radius").set(radius);
        volumeShader.safeGetUniform("Bevel").set((float) shape.bevel());
        volumeShader.safeGetUniform("CoreSpan").set(shape.coreBottom(), shape.coreTop());
        volumeShader.safeGetUniform("Ignition").set(reactor.ignitedAt == Long.MIN_VALUE ? NO_IGNITION
                : (float) Math.max(0.0D, (now - reactor.ignitedAt) / 20.0D));
    }

    private static void drawBloom(Tier tier) {
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderTarget quarterSource = glowTarget;
        if (tier.halfBloom()) {
            blurPass(glowTarget, halfA, 0, 1.0F / glowTarget.width, 1.0F / glowTarget.height);
            blurPass(halfA, halfB, 1, 1.0F / halfA.width, 0.0F);
            blurPass(halfB, halfA, 1, 0.0F, 1.0F / halfA.height);
            quarterSource = halfA;
        }
        blurPass(quarterSource, quarterA, 0, 1.0F / quarterSource.width, 1.0F / quarterSource.height);
        blurPass(quarterA, quarterB, 1, 1.6F / quarterA.width, 0.0F);
        blurPass(quarterB, quarterA, 1, 0.0F, 1.6F / quarterA.height);
        blurPass(quarterA, eighthA, 0, 1.0F / quarterA.width, 1.0F / quarterA.height);
        blurPass(eighthA, eighthB, 1, 2.2F / eighthA.width, 0.0F);
        blurPass(eighthB, eighthA, 1, 0.0F, 2.2F / eighthA.height);
    }

    private static void blurPass(RenderTarget source, RenderTarget destination, int mode, float stepX, float stepY) {
        destination.bindWrite(true);
        RenderSystem.setShader(() -> blurShader);
        RenderSystem.setShaderTexture(0, source.getColorTextureId());
        blurShader.safeGetUniform("Mode").set(mode);
        blurShader.safeGetUniform("TexelStep").set(stepX, stepY);
        drawScreenQuad(blurShader);
    }

    private static void composite(RenderTarget main, int framebuffer, Tier tier) {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        RenderSystem.viewport(0, 0, main.width, main.height);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShader(() -> compositeShader);
        RenderSystem.setShaderTexture(0, glowTarget.getColorTextureId());
        RenderSystem.setShaderTexture(2, quarterA.getColorTextureId());
        RenderSystem.setShaderTexture(3, eighthA.getColorTextureId());
        if (tier.halfBloom()) {
            RenderSystem.setShaderTexture(1, halfA.getColorTextureId());
            compositeShader.safeGetUniform("BloomStrength").set(BLOOM_NEAR, BLOOM_WIDE, BLOOM_ATMOSPHERE);
        } else {
            RenderSystem.setShaderTexture(1, quarterA.getColorTextureId());
            compositeShader.safeGetUniform("BloomStrength").set(0.0F, BLOOM_NEAR + BLOOM_WIDE, BLOOM_ATMOSPHERE);
        }
        drawScreenQuad(compositeShader);
    }

    private static void drawScreenQuad(ShaderInstance shader) {
        screenQuad.bind();
        screenQuad.drawWithShader(RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), shader);
        VertexBuffer.unbind();
    }

    private static void restoreState() {
        for (int i = 0; i < 4; i++) {
            RenderSystem.setShaderTexture(i, 0);
        }
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }

    private static void ensureResources(int width, int height, Tier tier) {
        if (glowTarget == null || depthCopy.width != width || depthCopy.height != height || targetTier != tier) {
            releaseTargets();
            targetTier = tier;
            depthCopy = new FloatTarget(width, height, GL_R32F, GL_RED);
            glowTarget = createTarget(Math.max(1, width / tier.divisor()), Math.max(1, height / tier.divisor()));
            if (tier.halfBloom()) {
                halfA = createTarget(Math.max(1, width / 2), Math.max(1, height / 2));
                halfB = createTarget(halfA.width, halfA.height);
            }
            quarterA = createTarget(Math.max(1, width / 4), Math.max(1, height / 4));
            quarterB = createTarget(quarterA.width, quarterA.height);
            eighthA = createTarget(Math.max(1, width / 8), Math.max(1, height / 8));
            eighthB = createTarget(eighthA.width, eighthA.height);
        }
        if (cube == null) {
            cube = buildCube();
        }
        if (screenQuad == null) {
            screenQuad = buildScreenQuad();
        }
    }

    private static TextureTarget createTarget(int width, int height) {
        TextureTarget target = new FloatTarget(width, height, GL_RGBA16F, GL_RGBA);
        target.setFilterMode(GL11.GL_LINEAR);
        return target;
    }

    private static final class FloatTarget extends TextureTarget {

        private final int internalFormat;
        private final int format;

        FloatTarget(int width, int height, int internalFormat, int format) {
            super(width, height, false, Minecraft.ON_OSX);
            this.internalFormat = internalFormat;
            this.format = format;
            specifyColour(width, height);
        }

        @Override
        public void createBuffers(int width, int height, boolean clearError) {
            super.createBuffers(width, height, clearError);
            if (internalFormat != 0) {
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
        for (TextureTarget target : new TextureTarget[] {
                depthCopy, glowTarget, halfA, halfB, quarterA, quarterB, eighthA, eighthB }) {
            if (target != null) {
                target.destroyBuffers();
            }
        }
        depthCopy = null;
        depthCopied = false;
        glowTarget = null;
        halfA = null;
        halfB = null;
        quarterA = null;
        quarterB = null;
        eighthA = null;
        eighthB = null;
        targetTier = null;
        idleFrames = 0;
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

    private static VertexBuffer buildScreenQuad() {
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

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = Math.max(0.0F, Math.min(1.0F, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0F - 2.0F * t);
    }
}
