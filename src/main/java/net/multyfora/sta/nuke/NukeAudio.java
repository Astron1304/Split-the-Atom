package net.multyfora.sta.nuke;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.multyfora.sta.StaSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@OnlyIn(Dist.CLIENT)
final class NukeAudio {

    private static final double AUDIBLE = 140.0D;
    private static final double AFTERWIND_DELAY = 3.2D;

    private static final class Tracked {
        final NukeClient.Blast blast;
        boolean seismic;
        boolean shock;
        boolean afterwind;
        double shockTime = Double.NaN;

        Tracked(NukeClient.Blast blast) {
            this.blast = blast;
        }
    }

    private static final List<Tracked> TRACKED = new ArrayList<>();
    private static final List<SoundInstance> PLAYING = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private NukeAudio() {
    }

    static void track(NukeClient.Blast blast) {
        TRACKED.removeIf(tracked -> tracked.blast.id == blast.id);
        TRACKED.add(new Tracked(blast));
    }

    static void stopAll() {
        TRACKED.clear();
        Minecraft mc = Minecraft.getInstance();
        for (SoundInstance sound : PLAYING) {
            mc.getSoundManager().stop(sound);
        }
        PLAYING.clear();
    }

    static double nearness(NukeClient.Blast blast, Vec3 listener) {
        return listener.distanceTo(blast.pos) / (NukeScale.FIREBALL * blast.scale);
    }

    static float loudness(double n) {
        return (float) (1.0D / (1.0D + Math.pow(n / 7.0D, 1.35D)));
    }

    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.gameRenderer == null) {
            if (!TRACKED.isEmpty()) {
                stopAll();
            }
            return;
        }
        PLAYING.removeIf(sound -> !mc.getSoundManager().isActive(sound));
        if (TRACKED.isEmpty()) {
            return;
        }
        Vec3 listener = mc.gameRenderer.getMainCamera().getPosition();
        double now = mc.level.getGameTime();
        for (Iterator<Tracked> it = TRACKED.iterator(); it.hasNext(); ) {
            Tracked tracked = it.next();
            NukeClient.Blast blast = tracked.blast;
            if (!blast.dimension.equals(mc.level.dimension())) {
                it.remove();
                continue;
            }
            double age = blast.age(now);
            double distance = listener.distanceTo(blast.pos);
            double n = nearness(blast, listener);
            if (n > AUDIBLE) {
                if (NukeScale.shockRadius(blast.power, age) > distance) {
                    it.remove();
                }
                continue;
            }
            boolean stale = age - NukeScale.shockArrival(blast.power, distance) > 6.0D;
            if (!tracked.seismic && age * NukeScale.SEISMIC_SPEED >= distance) {
                tracked.seismic = true;
                if (!stale && n > 1.5D) {
                    play(blast, StaSounds.NUKE_SEISMIC.get(), 0.9F * loudness(n * 0.8D), pitch(n, 0.0F));
                }
            }
            if (!tracked.shock && NukeScale.shockRadius(blast.power, age) >= distance) {
                tracked.shock = true;
                tracked.shockTime = age;
                if (!stale) {
                    shock(blast, n);
                }
            }
            if (tracked.shock && !tracked.afterwind && age - tracked.shockTime >= AFTERWIND_DELAY) {
                tracked.afterwind = true;
                if (!stale && n < 14.0D) {
                    play(blast, StaSounds.NUKE_AFTERWIND.get(), 0.85F * loudness(n * 1.3D), pitch(n, 0.04F));
                }
                it.remove();
            }
        }
    }

    private static void shock(NukeClient.Blast blast, double n) {
        float loud = loudness(n);
        float far = (float) smoothstep(5.0D, 16.0D, n);
        if (far < 1.0F) {
            play(blast, StaSounds.NUKE_BLAST.get(), loud * (1.0F - far), pitch(n, 0.05F));
        }
        if (far > 0.0F) {
            play(blast, StaSounds.NUKE_BLAST_FAR.get(), Math.min(1.0F, loud * 1.35F) * far, pitch(n, 0.05F));
        }
        play(blast, StaSounds.NUKE_ROAR.get(), Math.min(1.0F, loud * 1.2F), pitch(n, 0.04F));
        if (n < 18.0D) {
            play(blast, StaSounds.NUKE_WIND.get(), loudness(n * 1.4D), pitch(n, 0.06F));
        }
        if (n < 9.0D) {
            play(blast, StaSounds.NUKE_DEBRIS.get(), 0.9F * loudness(n * 1.6D), pitch(n, 0.08F));
        }
        if (n < 4.0D) {
            play(blast, StaSounds.NUKE_TINNITUS.get(), 0.32F * (float) (1.0D - smoothstep(1.5D, 4.0D, n)), 1.0F);
        }
    }

    private static float pitch(double n, float jitter) {
        float base = (float) (1.0D - 0.12D * smoothstep(4.0D, 40.0D, n));
        return base * (1.0F + (RANDOM.nextFloat() - 0.5F) * 2.0F * jitter);
    }

    private static void play(NukeClient.Blast blast, SoundEvent event, float volume, float pitch) {
        if (volume <= 0.01F) {
            return;
        }
        SoundInstance sound = new SimpleSoundInstance(event.getLocation(), SoundSource.BLOCKS, Math.min(1.0F, volume),
                pitch, RANDOM, false, 0, SoundInstance.Attenuation.NONE, blast.pos.x, blast.pos.y, blast.pos.z, false);
        Minecraft.getInstance().getSoundManager().play(sound);
        PLAYING.add(sound);
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = Math.max(0.0D, Math.min(1.0D, (x - edge0) / (edge1 - edge0)));
        return t * t * (3.0D - 2.0D * t);
    }
}
