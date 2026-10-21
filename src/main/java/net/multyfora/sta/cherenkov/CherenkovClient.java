package net.multyfora.sta.cherenkov;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

@OnlyIn(Dist.CLIENT)
public final class CherenkovClient {

    static final float ONSET_SECONDS = 0.05F;
    static final float FLASH_SPIKE = 2.4F;
    static final float FLASH_SPIKE_SECONDS = 0.25F;
    static final float FLASH_AFTERGLOW = 0.8F;
    static final float FLASH_AFTERGLOW_SECONDS = 1.2F;
    static final float FADE_OUT_SECONDS = 2.5F;
    static final float STOP_FADE_SECONDS = 1.2F;

    static final class Glow {
        final int id;
        final ResourceKey<Level> dimension;
        final double x;
        final double y;
        final double z;
        final float scale;
        final long startTick;
        final int durationTicks;
        final float seed;
        @Nullable
        final BlockPos vessel;
        double stoppedAt = Double.NaN;

        Glow(CherenkovStartPayload payload) {
            this.id = payload.id();
            this.dimension = payload.dimension();
            this.x = payload.x();
            this.y = payload.y();
            this.z = payload.z();
            this.scale = payload.scale();
            this.startTick = payload.startTick();
            this.durationTicks = payload.durationTicks();
            this.vessel = payload.vessel().orElse(null);
            int h = payload.id() * 0x9E3779B1;
            h ^= h >>> 15;
            h *= 0x85EBCA77;
            h ^= h >>> 13;
            this.seed = (h & 0xFFFF) / 65535.0F * 97.0F;
        }

        float age(double now) {
            return (float) ((now - startTick) / 20.0D);
        }

        float envelope(double now) {
            float age = age(now);
            float remaining = (float) ((startTick + durationTicks - now) / 20.0D);
            float in = Math.max(0.0F, Math.min(1.0F, age / ONSET_SECONDS));
            float t = Math.max(age, 0.0F);
            float flash = FLASH_SPIKE * (float) Math.exp(-t / FLASH_SPIKE_SECONDS)
                    + FLASH_AFTERGLOW * (float) Math.exp(-t / FLASH_AFTERGLOW_SECONDS);
            float out = smooth(remaining / FADE_OUT_SECONDS);
            float stop = Double.isNaN(stoppedAt) ? 1.0F : smooth(1.0F - (float) ((now - stoppedAt) / 20.0D) / STOP_FADE_SECONDS);
            return in * (1.0F + flash) * out * stop;
        }

        boolean finished(double now) {
            if (!Double.isNaN(stoppedAt)) {
                return now - stoppedAt > STOP_FADE_SECONDS * 20.0D;
            }
            return now > startTick + durationTicks;
        }

        private static float smooth(float t) {
            t = Math.max(0.0F, Math.min(1.0F, t));
            return t * t * (3.0F - 2.0F * t);
        }
    }

    private static final Map<Integer, Glow> GLOWS = new HashMap<>();
    private static double lastNow = Double.NEGATIVE_INFINITY;

    private CherenkovClient() {
    }

    public static void registerClientHooks(IEventBus modEventBus) {
        modEventBus.addListener(CherenkovRenderer::onRegisterShaders);
        NeoForge.EVENT_BUS.addListener(CherenkovRenderer::onRenderStage);
        NeoForge.EVENT_BUS.addListener(CherenkovClient::onLoggingOut);
    }

    public static void handleStart(CherenkovStartPayload payload) {
        GLOWS.put(payload.id(), new Glow(payload));
    }

    public static void handleStop(CherenkovStopPayload payload) {
        double now = currentTime();
        if (payload.id() == CherenkovStopPayload.ALL) {
            for (Glow glow : GLOWS.values()) {
                markStopped(glow, now);
            }
        } else {
            Glow glow = GLOWS.get(payload.id());
            if (glow != null) {
                markStopped(glow, now);
            }
        }
    }

    private static void markStopped(Glow glow, double now) {
        if (Double.isNaN(glow.stoppedAt)) {
            glow.stoppedAt = now;
        }
    }

    private static double currentTime() {
        ClientLevel level = Minecraft.getInstance().level;
        return level == null ? lastNow : Math.max(lastNow, level.getGameTime());
    }

    static boolean isEmpty() {
        return GLOWS.isEmpty();
    }

    static Collection<Glow> glows() {
        return GLOWS.values();
    }

    static double frameTime(ClientLevel level, float partialTick) {
        double now = level.getGameTime() + partialTick;
        if (now < lastNow && lastNow - now < 100.0D) {
            now = lastNow;
        }
        lastNow = now;
        return now;
    }

    static void prune(ClientLevel level, double now) {
        ResourceKey<Level> dimension = level.dimension();
        GLOWS.values().removeIf(glow -> !glow.dimension.equals(dimension) || glow.finished(now));
    }

    static void clear() {
        GLOWS.clear();
        lastNow = Double.NEGATIVE_INFINITY;
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        CherenkovRenderer.releaseTargets();
    }
}
