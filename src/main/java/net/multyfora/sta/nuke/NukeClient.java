package net.multyfora.sta.nuke;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@OnlyIn(Dist.CLIENT)
public final class NukeClient {

    static final class Blast {
        final int id;
        final ResourceKey<Level> dimension;
        final Vec3 pos;
        final float power;
        final double groundY;
        final double solidY;
        final double clientStart;
        final double scale;
        final double cloudTimeScale;
        final double lifetimeSeconds;
        final float seed;
        boolean afterimageCaptured;
        float afterimageU;
        float afterimageV;
        float afterimageSize;
        float afterimagePeak;
        float flashSeen;
        double adapt;
        long adaptNanos;

        Blast(NukeStartPayload payload, double clientStart) {
            this.id = payload.id();
            this.dimension = payload.dimension();
            this.pos = new Vec3(payload.x(), payload.y(), payload.z());
            this.power = payload.power();
            this.groundY = payload.groundY();
            this.solidY = payload.solidY();
            this.clientStart = clientStart;
            this.scale = NukeScale.scale(power);
            this.cloudTimeScale = NukeScale.cloudTimeScale(power);
            this.lifetimeSeconds = NukeEffects.visibleSeconds(power);
            int h = payload.id() * 0x9E3779B1 ^ (int) payload.startTick();
            h ^= h >>> 15;
            h *= 0x85EBCA77;
            h ^= h >>> 13;
            this.seed = (h & 0xFFFF) / 65535.0F * 61.0F;
        }

        double age(double now) {
            return (now - clientStart) / 20.0D;
        }

        double burstHeight() {
            return Math.min((pos.y - groundY) / scale, 400.0D);
        }

        double solidHeight() {
            return Math.min((pos.y - solidY) / scale, 400.0D);
        }

        boolean finished(double now) {
            return age(now) > lifetimeSeconds;
        }
    }

    private static final Map<Integer, Blast> BLASTS = new LinkedHashMap<>();
    private static final double RESYNC_TOLERANCE_TICKS = 40.0D;
    private static long ticks;
    private static double lastNow;

    private NukeClient() {
    }

    public static void registerClientHooks(IEventBus modEventBus) {
        modEventBus.addListener(NukeRenderer::onRegisterShaders);
        NeoForge.EVENT_BUS.addListener(NukeRenderer::onRenderStage);
        NeoForge.EVENT_BUS.addListener(NukeAudio::onClientTick);
        NeoForge.EVENT_BUS.addListener(NukeCamera::onComputeCameraAngles);
        NeoForge.EVENT_BUS.addListener(NukeCamera::onComputeFov);
        NeoForge.EVENT_BUS.addListener(NukeClient::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(NukeClient::onClientTick);
        NukeNoise.prepare();
        NukeLodDepth.init();
    }

    public static void handleStart(NukeStartPayload payload) {
        double clientStart = ticks - (payload.serverTick() - payload.startTick());
        Blast known = BLASTS.get(payload.id());
        if (known != null && Math.abs(known.clientStart - clientStart) <= RESYNC_TOLERANCE_TICKS) {
            return;
        }
        Blast blast = new Blast(payload, clientStart);
        BLASTS.put(blast.id, blast);
        NukeAudio.track(blast);
    }

    public static void handleClear() {
        BLASTS.clear();
        NukeAudio.stopAll();
    }

    static boolean isEmpty() {
        return BLASTS.isEmpty();
    }

    static Collection<Blast> blasts() {
        return BLASTS.values();
    }

    static double frameTime(float partialTick) {
        lastNow = Math.max(lastNow, ticks + partialTick);
        return lastNow;
    }

    static double tickTime() {
        return Math.max(lastNow, ticks);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !mc.isPaused() && mc.level.tickRateManager().runsNormally()) {
            ticks++;
        }
        if (mc.level != null) {
            Emp.tickClient(mc.level);
        }
    }

    static void prune(ClientLevel level, double now) {
        ResourceKey<Level> dimension = level.dimension();
        BLASTS.values().removeIf(blast -> !blast.dimension.equals(dimension) || blast.finished(now));
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        BLASTS.clear();
        Emp.clearClient();
        NukeAudio.stopAll();
        NukeRenderer.releaseTargets();
    }

    static double coreTemperature(double tau) {
        return 300.0D + 12000.0D * Math.exp(-tau / 0.07D) + 5200.0D * Math.exp(-tau / 0.9D)
                + 3000.0D * Math.exp(-tau / 14.0D) + 900.0D * Math.exp(-tau / 40.0D) + 500.0D * Math.exp(-tau / 16.0D);
    }

    static double cloudRise(double tau) {
        return 62.0D * NukeScale.CLOUD * (1.0D - Math.exp(-Math.pow(Math.max(tau - 2.6D, 0.0D) / 36.0D, 1.05D)));
    }

    static double pulse(double seconds) {
        double first = Math.exp(-Math.max(seconds, 0.0D) / 0.006D);
        double second = Math.pow(Math.min(Math.max(seconds, 0.0D) / 0.11D, 1.0D), 1.6D);
        return Math.max(first, 0.12D + 0.88D * second);
    }

    static double flash(double seconds) {
        if (seconds < 0.0D) {
            return 0.0D;
        }
        double first = Math.exp(-seconds / 0.2D);
        double second = Math.pow(Math.min(seconds / 0.5D, 1.0D), 2.5D) * Math.exp(-Math.max(seconds - 0.5D, 0.0D) / 1.3D);
        return Math.min(1.0D, first + 0.9D * second);
    }

    static float[] blackbody(double kelvin) {
        double r = planck(0.610D, kelvin);
        double g = planck(0.550D, kelvin);
        double b = planck(0.465D, kelvin);
        double max = Math.max(r, Math.max(g, b));
        if (max <= 0.0D) {
            return new float[] { 0.0F, 0.0F, 0.0F };
        }
        return new float[] { (float) (r / max), (float) (g / max), (float) (b / max) };
    }

    private static double planck(double microns, double kelvin) {
        return 1.0D / (Math.pow(microns, 5.0D) * (Math.exp(14388.0D / (microns * kelvin)) - 1.0D));
    }

    static double glow(double kelvin) {
        return kelvin < 700.0D ? 0.0D : Math.pow(kelvin / 6000.0D, 3.2D) * (1.0D - Math.exp(-(kelvin - 700.0D) / 150.0D));
    }
}
