package net.multyfora.sta.radiation;

import java.util.List;
import java.util.function.Supplier;

import net.multyfora.sta.StaSounds;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public enum MedicalMotion {
    BOTTLE("bottle", 48, List.of(
            cue(7, StaSounds.MEDICAL_CAP_TWIST, 0.5F, 1.0F),
            cue(11, StaSounds.MEDICAL_CAP_TWIST, 0.5F, 0.94F),
            cue(14, StaSounds.MEDICAL_CAP_OFF, 0.55F, 1.0F),
            cue(21, StaSounds.MEDICAL_PILLS, 0.4F, 1.0F),
            cue(24, StaSounds.MEDICAL_PILLS, 0.35F, 1.06F),
            cue(26, StaSounds.MEDICAL_PILL_DROP, 0.35F, 1.0F),
            cue(33, StaSounds.MEDICAL_SWALLOW, 0.45F, 1.0F),
            cue(42, StaSounds.MEDICAL_CAP_ON, 0.5F, 1.0F))),
    BLISTER("blister", 40, List.of(
            cue(11, StaSounds.MEDICAL_FOIL, 0.55F, 1.0F),
            cue(13, StaSounds.MEDICAL_PILL_DROP, 0.3F, 1.1F),
            cue(24, StaSounds.MEDICAL_SWALLOW, 0.45F, 1.0F))),
    SYRINGE("syringe", 64, List.of(
            cue(9, StaSounds.MEDICAL_SYRINGE_CAP, 0.55F, 1.0F),
            cue(15, StaSounds.MEDICAL_FLICK, 0.4F, 1.0F),
            cue(18, StaSounds.MEDICAL_FLICK, 0.35F, 1.08F),
            cue(48, StaSounds.MEDICAL_GUARD, 0.5F, 1.0F))),
    ANALYZER("analyzer", 56, List.of(
            cue(4, StaSounds.MEDICAL_BEEP, 0.3F, 1.0F),
            cue(13, StaSounds.MEDICAL_LANCET, 0.55F, 1.0F),
            cue(23, StaSounds.MEDICAL_BEEP, 0.3F, 1.19F),
            cue(29, StaSounds.MEDICAL_BEEP, 0.12F, 0.84F),
            cue(34, StaSounds.MEDICAL_BEEP, 0.12F, 0.89F),
            cue(39, StaSounds.MEDICAL_BEEP, 0.12F, 0.94F),
            cue(44, StaSounds.MEDICAL_BEEP, 0.12F, 1.0F),
            cue(49, StaSounds.MEDICAL_BEEP, 0.12F, 1.06F))),
    SOAP("soap", 60, List.of(
            cue(6, StaSounds.MEDICAL_SCRUB, 0.45F, 1.0F),
            cue(16, StaSounds.MEDICAL_SCRUB, 0.45F, 0.95F),
            cue(26, StaSounds.MEDICAL_SCRUB, 0.45F, 1.04F),
            cue(36, StaSounds.MEDICAL_SCRUB, 0.45F, 0.98F),
            cue(46, StaSounds.MEDICAL_SCRUB, 0.45F, 1.02F)));

    public record Cue(int tick, Supplier<SoundEvent> sound, float volume, float pitch) {
    }

    private final String id;
    private final int ticks;
    private final List<Cue> cues;

    MedicalMotion(String id, int ticks, List<Cue> cues) {
        this.id = id;
        this.ticks = ticks;
        this.cues = cues;
    }

    private static Cue cue(int tick, Supplier<SoundEvent> sound, float volume, float pitch) {
        return new Cue(tick, sound, volume, pitch);
    }

    public String id() {
        return id;
    }

    public int ticks() {
        return ticks;
    }

    public void play(Level level, LivingEntity entity, int remaining, float volumeScale) {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        int used = ticks - remaining;
        for (Cue cue : cues) {
            if (cue.tick() == used) {
                float pitch = cue.pitch() * (0.97F + entity.getRandom().nextFloat() * 0.06F);
                level.playSound(null, entity.getX(), entity.getEyeY() - 0.3D, entity.getZ(), cue.sound().get(),
                        entity instanceof ServerPlayer ? SoundSource.PLAYERS : SoundSource.NEUTRAL,
                        cue.volume() * volumeScale, pitch);
            }
        }
    }

    public static MedicalMotion of(TreatmentItem.Kind kind) {
        return switch (kind) {
            case IODINE, ANTIBIOTIC -> BLISTER;
            case CHELATOR, ANTIEMETIC -> BOTTLE;
            case STIMULANT -> SYRINGE;
        };
    }
}
