package net.multyfora.sta.radiation.client;

import com.mojang.blaze3d.systems.RenderSystem;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaClientConfig;
import net.multyfora.sta.StaSounds;
import net.multyfora.sta.radiation.RadiationNetwork;
import net.multyfora.sta.radiation.RadiationStatusPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import net.neoforged.neoforge.client.event.ViewportEvent;

public final class SicknessEffects {

    private static final ResourceLocation VIGNETTE =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "textures/misc/radiation_vignette.png");
    private static final float EASE = 0.04F;

    private static float nausea;
    private static float fatigue;
    private static float fever;
    private static float bleeding;
    private static float vascular;
    private static float critical;
    private static int bleedFlash;
    private static int retch;
    private static int collapse;
    private static int collapseLength;
    private static int heartbeat;
    private static int breath;
    private static long time;

    private SicknessEffects() {
    }

    public static void onEvent(int event) {
        switch (event) {
            case RadiationNetwork.EVENT_VOMIT -> retch = 24;
            case RadiationNetwork.EVENT_BLEED -> bleedFlash = 30;
            case RadiationNetwork.EVENT_COLLAPSE -> {
                collapseLength = 70;
                collapse = collapseLength;
            }
            default -> {
            }
        }
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.isPaused()) {
            return;
        }
        time++;
        RadiationStatusPayload status = ClientRadiation.status();
        boolean exempt = status.exempt() || !mc.player.isAlive();
        nausea = approach(nausea, exempt ? 0.0F : status.nausea());
        fatigue = approach(fatigue, exempt ? 0.0F : status.fatigue());
        fever = approach(fever, exempt ? 0.0F : status.fever());
        bleeding = approach(bleeding, exempt ? 0.0F : status.bleeding());
        vascular = approach(vascular, exempt ? 0.0F : status.vascular());
        critical = approach(critical, exempt ? 0.0F : Mth.clamp(status.failure(), 0.0F, 1.0F));
        if (exempt) {
            collapse = 0;
        }
        if (bleedFlash > 0) {
            bleedFlash--;
        }
        if (retch > 0) {
            retch--;
        }
        if (collapse > 0) {
            collapse--;
        }
        audio(mc);
    }

    private static float approach(float value, float target) {
        float next = value + (target - value) * EASE;
        return Math.abs(next) < 1.0E-4F ? 0.0F : next;
    }

    private static void audio(Minecraft mc) {
        if (!StaClientConfig.radiationSicknessAudio()) {
            return;
        }
        float severity = Math.max(critical, Math.max(vascular, fever * 0.7F));
        if (severity > 0.25F) {
            if (--heartbeat <= 0) {
                float bpm = 70.0F + 70.0F * severity;
                heartbeat = Math.round(1200.0F / bpm);
                play(mc, StaSounds.SICK_HEARTBEAT.get(), 0.2F + 0.45F * severity, 0.95F + 0.1F * severity);
            }
        } else {
            heartbeat = 0;
        }
        float laboured = Math.max(critical, Math.max(vascular, fatigue - 0.5F));
        if (laboured > 0.35F) {
            if (--breath <= 0) {
                breath = 70 + mc.player.getRandom().nextInt(50) - Math.round(30.0F * laboured);
                play(mc, StaSounds.SICK_BREATH.get(), 0.15F + 0.3F * laboured, 0.9F + mc.player.getRandom().nextFloat() * 0.15F);
            }
        } else {
            breath = 40;
        }
    }

    private static void play(Minecraft mc, SoundEvent event, float volume, float pitch) {
        mc.getSoundManager().play(new SimpleSoundInstance(event.getLocation(), SoundSource.PLAYERS, volume, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D,
                true));
    }

    private static float strength() {
        Minecraft mc = Minecraft.getInstance();
        return StaClientConfig.radiationScreenEffects() * mc.options.screenEffectScale().get().floatValue();
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        float scale = strength();
        if (scale <= 0.0F) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float t = (time + partial) / 20.0F;
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();

        float dark = 0.5F * (float) Math.pow(fatigue, 1.3D) + 0.25F * critical;
        if (fatigue > 0.5F) {
            float blink = Mth.sin(t * 0.9F);
            dark += Math.max(0.0F, blink - 0.92F) * 3.0F * (fatigue - 0.5F);
        }
        vignette(graphics, width, height, 0.03F, 0.025F, 0.02F, dark * scale);

        float queasy = nausea * (0.46F + 0.1F * Mth.sin(t * 1.3F)) + 0.25F * vascular;
        vignette(graphics, width, height, 0.32F, 0.36F, 0.18F, queasy * scale);

        float pulse = 0.5F + 0.5F * Mth.sin(t * (4.0F + 3.0F * fever));
        vignette(graphics, width, height, 0.62F, 0.22F, 0.08F, fever * (0.18F + 0.1F * pulse) * scale);

        float blood = 0.1F * bleeding + 0.55F * (bleedFlash / 30.0F) * (bleedFlash / 30.0F);
        vignette(graphics, width, height, 0.45F, 0.02F, 0.02F, blood * scale);

        if (retch > 0) {
            float r = retch / 24.0F;
            vignette(graphics, width, height, 0.25F, 0.22F, 0.06F, 0.45F * r * scale);
        }

        if (collapse > 0) {
            float age = collapseLength - collapse + partial;
            float in = Mth.clamp(age / 10.0F, 0.0F, 1.0F);
            float out = Mth.clamp((collapse - partial) / 25.0F, 0.0F, 1.0F);
            float black = Math.min(in, out) * 0.93F;
            graphics.fill(0, 0, width, height, ((int) (black * 255.0F) << 24));
        }
    }

    private static void vignette(GuiGraphics graphics, int width, int height, float r, float g, float b, float alpha) {
        if (alpha <= 0.004F) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        graphics.setColor(r, g, b, Mth.clamp(alpha, 0.0F, 1.0F));
        graphics.blit(VIGNETTE, 0, 0, -90, 0.0F, 0.0F, width, height, width, height);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused() || !StaClientConfig.radiationCameraSway()) {
            return;
        }
        float scale = strength();
        float sway = Math.max(nausea, vascular * 1.4F) * scale;
        float t = (float) ((time + event.getPartialTick()) / 20.0D);
        float pitch = 0.0F;
        float roll = 0.0F;
        if (sway > 0.002F) {
            roll += (Mth.sin(t * 0.71F) * 0.7F + Mth.sin(t * 0.37F + 1.3F) * 0.3F) * 2.6F * sway;
            pitch += Mth.sin(t * 0.53F + 0.4F) * 1.1F * sway;
        }
        if (retch > 0) {
            float r = retch / 24.0F;
            pitch += Mth.sin(r * Mth.PI) * 7.0F * scale;
        }
        if (collapse > 0) {
            float age = collapseLength - collapse + (float) event.getPartialTick();
            float droop = Math.min(Mth.clamp(age / 12.0F, 0.0F, 1.0F), Mth.clamp(collapse / 25.0F, 0.0F, 1.0F));
            pitch += 14.0F * droop * scale;
            roll += 6.0F * droop * scale;
        }
        if (pitch != 0.0F || roll != 0.0F) {
            event.setPitch(event.getPitch() + pitch);
            event.setRoll(event.getRoll() + roll);
        }
    }

    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused() || !StaClientConfig.radiationCameraSway()) {
            return;
        }
        float scale = strength() * mc.options.fovEffectScale().get().floatValue();
        float wobble = Math.max(nausea, vascular) * scale;
        if (wobble <= 0.002F) {
            return;
        }
        float t = (float) ((time + event.getPartialTick()) / 20.0D);
        event.setFOV(event.getFOV() + Mth.sin(t * 0.83F) * 2.2F * wobble);
    }
}
