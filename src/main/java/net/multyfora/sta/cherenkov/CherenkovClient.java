package net.multyfora.sta.cherenkov;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.multyfora.sta.reactor.ReactorCore;
import net.multyfora.sta.reactor.ReactorTuning;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

    static final float REACTOR_EASE_SECONDS = 1.5F;
    static final long IGNITION_FRESH_TICKS = 40L;

    static final class Reactor {
        final BlockPos pos;
        final float seed;
        SteelVatStructure.Shape shape;
        ReactorCore.Snapshot core;
        boolean idle;
        float shown;
        long ignitedAt = Long.MIN_VALUE;
        double lastFrame = Double.NaN;
        boolean textureStale = true;
        int texture;
        int lightTexture;
        long lightTick = Long.MIN_VALUE;
        @Nullable
        ReactorLightField light;

        Reactor(BlockPos pos, SteelVatStructure.Shape shape, ReactorCore.Snapshot core) {
            this.pos = pos.immutable();
            this.shape = shape;
            this.core = core;
            this.seed = (float) (Math.floorMod(pos.asLong() * 0x9E3779B97F4A7C15L >>> 40, 65536L) / 65535.0D * 97.0D);
            this.shown = brightness(core);
        }

        static float brightness(ReactorCore.Snapshot core) {
            double rods = core.power() / ReactorTuning.ROD_POWER;
            return (float) Math.min(1.5D, 0.6D + 0.15D * Math.sqrt(rods));
        }

        float advance(double now) {
            float elapsed = Double.isNaN(lastFrame) ? 0.0F : (float) Math.max(0.0D, (now - lastFrame) / 20.0D);
            lastFrame = now;
            float target = idle ? 0.0F : brightness(core);
            shown += (target - shown) * (1.0F - (float) Math.exp(-elapsed / (REACTOR_EASE_SECONDS / 3.0F)));
            if (idle && shown < 0.002F) {
                shown = 0.0F;
            }
            return shown;
        }
    }

    private static final Map<Integer, Glow> GLOWS = new HashMap<>();
    private static final Map<BlockPos, Reactor> REACTORS = new HashMap<>();
    private static double lastNow = Double.NEGATIVE_INFINITY;

    private CherenkovClient() {
    }

    public static void registerClientHooks(IEventBus modEventBus) {
        modEventBus.addListener(CherenkovRenderer::onRegisterShaders);
        NeoForge.EVENT_BUS.addListener(CherenkovRenderer::onRenderStage);
        NeoForge.EVENT_BUS.addListener(CherenkovClient::onLoggingOut);
    }

    public static void trackReactor(BlockPos pos, SteelVatStructure.Shape shape, ReactorCore.Snapshot core,
            long ignitedAt) {
        Reactor reactor = REACTORS.get(pos);
        if (reactor == null || !reactor.shape.equals(shape)) {
            if (reactor != null) {
                CherenkovRenderer.releaseReactor(reactor);
            }
            reactor = new Reactor(pos, shape, core);
            REACTORS.put(pos.immutable(), reactor);
        }
        reactor.idle = false;
        ignite(reactor, ignitedAt);
        if (!reactor.core.equals(core)) {
            reactor.core = core;
            reactor.textureStale = true;
        }
    }

    private static void ignite(Reactor reactor, long ignitedAt) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || ignitedAt == Long.MIN_VALUE || ignitedAt == reactor.ignitedAt
                || level.getGameTime() - ignitedAt > IGNITION_FRESH_TICKS) {
            return;
        }
        reactor.ignitedAt = ignitedAt;
        reactor.shown = Reactor.brightness(reactor.core);
        BlockPos floor = reactor.shape.center();
        double x = floor.getX() + 0.5D;
        double y = floor.getY() + 1.0D + reactor.shape.height() * 0.5D;
        double z = floor.getZ() + 0.5D;
        level.playLocalSound(x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.5F, 0.55F, false);
        level.playLocalSound(x, y, z, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 2.0F, 0.75F, false);
        level.playLocalSound(x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.45F, 0.5F, false);
    }

    public static void idleReactor(BlockPos pos) {
        Reactor reactor = REACTORS.get(pos);
        if (reactor != null) {
            reactor.idle = true;
        }
    }

    public static void dropReactor(BlockPos pos) {
        Reactor reactor = REACTORS.remove(pos);
        if (reactor != null) {
            CherenkovRenderer.releaseReactor(reactor);
        }
    }

    static Collection<Reactor> reactors() {
        return REACTORS.values();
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
        return GLOWS.isEmpty() && REACTORS.isEmpty();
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
        REACTORS.values().removeIf(reactor -> {
            float shown = reactor.advance(now);
            boolean faded = (reactor.idle && shown <= 0.0F) || !level.isLoaded(reactor.pos)
                    || !(level.getBlockEntity(reactor.pos) instanceof SteelVatBlockEntity);
            if (faded) {
                CherenkovRenderer.releaseReactor(reactor);
            }
            return faded;
        });
    }

    static void clear() {
        GLOWS.clear();
        for (Reactor reactor : REACTORS.values()) {
            CherenkovRenderer.releaseReactor(reactor);
        }
        REACTORS.clear();
        lastNow = Double.NEGATIVE_INFINITY;
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
        CherenkovRenderer.releaseTargets();
    }
}
