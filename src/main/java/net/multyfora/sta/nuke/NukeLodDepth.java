package net.multyfora.sta.nuke;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import javax.annotation.Nullable;

import org.joml.Matrix4f;

import net.multyfora.sta.SplittheAtom;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.ModList;

@OnlyIn(Dist.CLIENT)
final class NukeLodDepth {

    record Source(int texture, Matrix4f inverseProjection, float ndcScale, float ndcBias, float skyDepth) {
    }

    private static boolean distantHorizons;
    private static long frame;
    private static boolean irisTried;
    @Nullable
    private static Method irisPipelineManager;
    @Nullable
    private static Method irisPipeline;
    @Nullable
    private static Method irisDhCompat;
    @Nullable
    private static Method irisDhDepth;
    @Nullable
    private static Method irisDhProjection;
    @Nullable
    private static Method irisDhIncompatible;

    private static boolean voxyTried;
    @Nullable
    private static Method voxySystem;
    @Nullable
    private static Field voxyPipeline;
    @Nullable
    private static Field voxyFramebuffer;
    @Nullable
    private static Method voxyDepthTexture;
    @Nullable
    private static Field voxyTextureId;
    @Nullable
    private static Method voxyViewport;
    @Nullable
    private static Field voxyProjection;

    private NukeLodDepth() {
    }

    static void init() {
        ModList mods = ModList.get();
        if (mods.isLoaded("distanthorizons")) {
            try {
                NukeDistantHorizons.register();
                distantHorizons = true;
            } catch (RuntimeException | LinkageError e) {
                SplittheAtom.LOGGER.warn("This Distant Horizons version has no usable API, LODs will not hide detonations", e);
            }
        }
    }

    static long frame() {
        return frame;
    }

    static void endFrame() {
        frame++;
    }

    static void disableDistantHorizons() {
        distantHorizons = false;
    }

    @Nullable
    static Source distantHorizons(boolean shaderPack) {
        if (!distantHorizons) {
            return null;
        }
        if (shaderPack) {
            Source iris = irisDistantHorizons();
            if (iris != null) {
                return iris;
            }
        }
        return NukeDistantHorizons.depth();
    }

    @Nullable
    private static Source irisDistantHorizons() {
        if (!irisTried) {
            irisTried = true;
            try {
                Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
                irisPipelineManager = iris.getMethod("getPipelineManager");
                irisPipeline = irisPipelineManager.getReturnType().getMethod("getPipelineNullable");
                irisDhCompat = Class.forName("net.irisshaders.iris.pipeline.WorldRenderingPipeline").getMethod("getDHCompat");
                Class<?> compat = Class.forName("net.irisshaders.iris.compat.dh.DHCompat");
                irisDhDepth = compat.getMethod("getDepthTex");
                irisDhProjection = compat.getMethod("getProjection");
                irisDhIncompatible = compat.getMethod("lastPackIncompatible");
            } catch (ReflectiveOperationException | LinkageError e) {
                irisPipelineManager = null;
                SplittheAtom.LOGGER.debug("Iris' Distant Horizons support not found", e);
            }
        }
        if (irisPipelineManager == null) {
            return null;
        }
        try {
            if ((boolean) irisDhIncompatible.invoke(null)) {
                return null;
            }
            Object pipeline = irisPipeline.invoke(irisPipelineManager.invoke(null));
            Object compat = pipeline == null ? null : irisDhCompat.invoke(pipeline);
            if (compat == null) {
                return null;
            }
            int texture = (int) irisDhDepth.invoke(compat);
            if (texture == 0) {
                return null;
            }
            Matrix4f projection = (Matrix4f) irisDhProjection.invoke(null);
            return new Source(texture, projection.invert(), 2.0F, -1.0F, 1.0F);
        } catch (ReflectiveOperationException | RuntimeException e) {
            irisPipelineManager = null;
            SplittheAtom.LOGGER.warn("Could not read Iris' Distant Horizons depth", e);
            return null;
        }
    }

    @Nullable
    static Source voxy() {
        if (!voxyTried) {
            voxyTried = true;
            if (ModList.get().isLoaded("voxy")) {
                findVoxy();
            }
        }
        if (voxySystem == null) {
            return null;
        }
        try {
            Object system = voxySystem.invoke(null);
            if (system == null) {
                return null;
            }
            Object viewport = voxyViewport.invoke(system);
            Object pipeline = voxyPipeline.get(system);
            if (viewport == null || pipeline == null) {
                return null;
            }
            Object texture = voxyDepthTexture.invoke(voxyFramebuffer.get(pipeline));
            Matrix4f projection = (Matrix4f) voxyProjection.get(viewport);
            int id = texture == null ? 0 : voxyTextureId.getInt(texture);
            if (id == 0 || projection == null) {
                return null;
            }
            return new Source(id, new Matrix4f(projection).invert(), 2.0F, -1.0F, 1.0F);
        } catch (ReflectiveOperationException | RuntimeException e) {
            voxySystem = null;
            SplittheAtom.LOGGER.warn("Could not read Voxy's depth, its LODs will be treated as sky", e);
            return null;
        }
    }

    private static void findVoxy() {
        for (String holder : new String[] { "me.cortex.voxy.client.core.IGetVoxyRenderSystem",
                "me.cortex.voxy.client.core.IVoxyRenderSystemHolder" }) {
            try {
                Method getter = Class.forName(holder).getMethod("getNullable");
                Class<?> system = getter.getReturnType();
                voxyPipeline = system.getDeclaredField("pipeline");
                voxyPipeline.setAccessible(true);
                voxyViewport = system.getMethod("getViewport");
                voxyFramebuffer = voxyPipeline.getType().getField("fb");
                voxyDepthTexture = voxyFramebuffer.getType().getMethod("getDepthTex");
                voxyTextureId = voxyDepthTexture.getReturnType().getField("id");
                voxyProjection = voxyViewport.getReturnType().getField("projection");
                voxySystem = getter;
                return;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                SplittheAtom.LOGGER.debug("Voxy render system not found through {}", holder, e);
            }
        }
        SplittheAtom.LOGGER.warn("Voxy is installed but its depth could not be found, its LODs will be treated as sky");
    }
}
