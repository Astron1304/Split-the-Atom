package net.multyfora.sta.radiation;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public final class PlayerRadiation {

    public static final Codec<PlayerRadiation> CODEC = CompoundTag.CODEC.xmap(PlayerRadiation::fromTag,
            PlayerRadiation::toTag);

    public static final int HISTORY_HOURS = 24;
    public static final int SAMPLE_DAYS = 32;
    public static final double CANCER_FLOOR = 0.5D;

    private static final String KEY_LIFETIME = "Lifetime";
    private static final String KEY_SKIN = "SkinDose";
    private static final String KEY_EXTERNAL = "External";
    private static final String KEY_INTERNAL = "Internal";
    private static final String KEY_RADIOIODINE = "Radioiodine";
    private static final String KEY_RATE = "Rate";
    private static final String KEY_SKIN_RATE = "SkinRate";
    private static final String KEY_BODY = "Body";
    private static final String KEY_ROLLED = "Rolled";
    private static final String KEY_SUPPORT = "Support";
    private static final String KEY_SUPPORT_WARM = "SupportWarm";
    private static final String KEY_ANTIBIOTIC = "Antibiotic";
    private static final String KEY_ANTIEMETIC = "Antiemetic";
    private static final String KEY_CHELATION = "Chelation";
    private static final String KEY_IODINE = "Iodine";
    private static final String KEY_CANCER = "Cancer";
    private static final String KEY_CANCER_CLOCK = "CancerClock";
    private static final String KEY_STAGE_CLOCK = "CancerStageClock";
    private static final String KEY_LAST_GAME = "LastGame";
    private static final String KEY_LAST_DAY = "LastDay";
    private static final String KEY_HISTORY = "History";
    private static final String KEY_HOUR_ACC = "HourAccumulator";
    private static final String KEY_HOUR_CLOCK = "HourClock";
    private static final String KEY_SAMPLES = "Samples";
    private static final String KEY_SAMPLE_COUNT = "SampleCount";
    private static final String KEY_SAMPLE_CLOCK = "SampleClock";
    private static final String KEY_PHASE = "Phase";
    private static final String KEY_FLAGS = "Flags";

    public static final int FLAG_SKIN_TOLD = 1;
    public static final int FLAG_SKIN_BLISTER_TOLD = 2;
    public static final int FLAG_SKIN_ULCER_TOLD = 4;
    public static final int FLAG_CANCER_TOLD = 8;
    public static final int FLAG_BLEEDING_TOLD = 16;
    public static final int FLAG_FEVER_TOLD = 32;

    public final Physiology body = new Physiology();

    public double lifetime;
    public double skinDose;
    public double external;
    public double internal;
    public double radioiodine;
    public double doseRate;
    public double skinRate;
    public double ambientRate;
    public boolean rolled;

    public double support;
    public double supportWarm;
    public double antibiotic;
    public double antiemetic;
    public double chelation;
    public double iodine;

    public int cancerStage;
    public double cancerClock;
    public double cancerStageClock;

    public long lastGame = -1L;
    public long lastDay = -1L;

    public final double[] history = new double[HISTORY_HOURS];
    public double hourAccumulator;
    public double hourClock;

    public final byte[] samples = new byte[SAMPLE_DAYS * 3];
    public int sampleCount;
    public double sampleClock;

    public Physiology.Phase phase = Physiology.Phase.HEALTHY;
    public int flags;

    public transient double pendingBody;
    public transient double pendingSkin;
    public transient long bleedUntil;
    public transient long collapseUntil;
    public transient boolean dirty = true;

    public boolean pristine() {
        return lifetime <= 0.0D && skinDose <= 0.0D && external <= 0.0D && internal <= 0.0D && radioiodine <= 0.0D
                && body.pristine() && cancerStage == 0 && support <= 0.0D && antibiotic <= 0.0D
                && antiemetic <= 0.0D && chelation <= 0.0D && iodine <= 0.0D && lastGame < 0L
                && hourAccumulator <= 0.0D && sampleCount == 0 && !rolled;
    }

    public void reset() {
        copyFrom(new PlayerRadiation());
    }

    public void copyFrom(PlayerRadiation other) {
        PlayerRadiation loaded = fromTag(other.toTag());
        body.load(loaded.body.save());
        lifetime = loaded.lifetime;
        skinDose = loaded.skinDose;
        external = loaded.external;
        internal = loaded.internal;
        radioiodine = loaded.radioiodine;
        doseRate = loaded.doseRate;
        skinRate = loaded.skinRate;
        ambientRate = loaded.ambientRate;
        rolled = loaded.rolled;
        support = loaded.support;
        supportWarm = loaded.supportWarm;
        antibiotic = loaded.antibiotic;
        antiemetic = loaded.antiemetic;
        chelation = loaded.chelation;
        iodine = loaded.iodine;
        cancerStage = loaded.cancerStage;
        cancerClock = loaded.cancerClock;
        cancerStageClock = loaded.cancerStageClock;
        lastGame = loaded.lastGame;
        lastDay = loaded.lastDay;
        System.arraycopy(loaded.history, 0, history, 0, history.length);
        hourAccumulator = loaded.hourAccumulator;
        hourClock = loaded.hourClock;
        System.arraycopy(loaded.samples, 0, samples, 0, samples.length);
        sampleCount = loaded.sampleCount;
        sampleClock = loaded.sampleClock;
        phase = loaded.phase;
        flags = loaded.flags;
        pendingBody = 0.0D;
        pendingSkin = 0.0D;
        bleedUntil = 0L;
        collapseUntil = 0L;
        dirty = true;
    }

    public void rollSensitivity(RandomSource random) {
        if (rolled) {
            return;
        }
        rolled = true;
        double spread = RadiationConfig.sensitivitySpread();
        body.sensitivity = Mth.clamp(1.0D + random.nextGaussian() * spread, 0.6D, 1.5D);
    }

    public void addAcuteDose(double gray) {
        addAcuteDose(gray, gray);
    }

    public void addAcuteDose(double gray, double skinGray) {
        if (gray <= 0.0D && skinGray <= 0.0D) {
            return;
        }
        pendingBody += Math.max(0.0D, gray);
        pendingSkin += Math.max(0.0D, skinGray);
        lifetime += Math.max(0.0D, gray);
        skinDose += Math.max(0.0D, skinGray);
        hourAccumulator += Math.max(0.0D, gray);
        dirty = true;
    }

    public double stimulantStrength() {
        if (support <= 0.0D) {
            return 0.0D;
        }
        double warmup = RadiationConfig.marrowWarmupDays() * RadiationConfig.bioDayTicks();
        return warmup <= 0.0D ? 1.0D : Math.min(1.0D, supportWarm / warmup);
    }

    public Physiology.Care care() {
        return new Physiology.Care(stimulantStrength(), antibiotic > 0.0D, antiemetic > 0.0D,
                RadiationConfig.treatmentEffect(), RadiationConfig.recoveryRate(), RadiationConfig.infectionChance());
    }

    public double nauseaFelt() {
        return body.felt(care());
    }

    public boolean treated() {
        return support > 0.0D || antibiotic > 0.0D || antiemetic > 0.0D || chelation > 0.0D || iodine > 0.0D;
    }

    public double recentDose(int hours) {
        double sum = hourAccumulator;
        for (int i = 0; i < Math.min(hours, HISTORY_HOURS) - 1; i++) {
            sum += history[i];
        }
        return sum;
    }

    public void rollHours(double hoursElapsed) {
        hourClock += hoursElapsed;
        int rolls = 0;
        while (hourClock >= 1.0D && rolls < HISTORY_HOURS) {
            hourClock -= 1.0D;
            System.arraycopy(history, 0, history, 1, history.length - 1);
            history[0] = hourAccumulator;
            hourAccumulator = 0.0D;
            rolls++;
        }
        if (hourClock >= 1.0D) {
            hourClock = 0.0D;
        }
    }

    public void sampleDays(double daysElapsed) {
        if (sampleCount == 0) {
            pushSample();
        }
        sampleClock += daysElapsed;
        int pushes = 0;
        while (sampleClock >= 1.0D && pushes < SAMPLE_DAYS) {
            sampleClock -= 1.0D;
            pushSample();
            pushes++;
        }
        if (sampleClock >= 1.0D) {
            sampleClock = 0.0D;
        }
    }

    private void pushSample() {
        System.arraycopy(samples, 0, samples, 3, samples.length - 3);
        samples[0] = pack(body.neutrophils);
        samples[1] = pack(body.platelets);
        samples[2] = pack(body.lymphocytes);
        sampleCount = Math.min(SAMPLE_DAYS, sampleCount + 1);
    }

    private static byte pack(double value) {
        return (byte) Mth.clamp(Math.round(value * 250.0D), 0, 250);
    }

    public static double unpack(byte value) {
        return (value & 0xFF) / 250.0D;
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.put(KEY_BODY, body.save());
        tag.putBoolean(KEY_ROLLED, rolled);
        tag.putDouble(KEY_LIFETIME, lifetime);
        tag.putDouble(KEY_SKIN, skinDose);
        tag.putDouble(KEY_EXTERNAL, external);
        tag.putDouble(KEY_INTERNAL, internal);
        tag.putDouble(KEY_RADIOIODINE, radioiodine);
        tag.putDouble(KEY_RATE, doseRate);
        tag.putDouble(KEY_SKIN_RATE, skinRate);
        tag.putDouble(KEY_SUPPORT, support);
        tag.putDouble(KEY_SUPPORT_WARM, supportWarm);
        tag.putDouble(KEY_ANTIBIOTIC, antibiotic);
        tag.putDouble(KEY_ANTIEMETIC, antiemetic);
        tag.putDouble(KEY_CHELATION, chelation);
        tag.putDouble(KEY_IODINE, iodine);
        tag.putInt(KEY_CANCER, cancerStage);
        tag.putDouble(KEY_CANCER_CLOCK, cancerClock);
        tag.putDouble(KEY_STAGE_CLOCK, cancerStageClock);
        tag.putLong(KEY_LAST_GAME, lastGame);
        tag.putLong(KEY_LAST_DAY, lastDay);
        long[] bits = new long[history.length];
        for (int i = 0; i < history.length; i++) {
            bits[i] = Double.doubleToLongBits(history[i]);
        }
        tag.putLongArray(KEY_HISTORY, bits);
        tag.putDouble(KEY_HOUR_ACC, hourAccumulator);
        tag.putDouble(KEY_HOUR_CLOCK, hourClock);
        tag.putByteArray(KEY_SAMPLES, samples.clone());
        tag.putInt(KEY_SAMPLE_COUNT, sampleCount);
        tag.putDouble(KEY_SAMPLE_CLOCK, sampleClock);
        tag.putInt(KEY_PHASE, phase.ordinal());
        tag.putInt(KEY_FLAGS, flags);
        return tag;
    }

    public static PlayerRadiation fromTag(CompoundTag tag) {
        PlayerRadiation data = new PlayerRadiation();
        data.body.load(tag.getCompound(KEY_BODY));
        data.rolled = tag.getBoolean(KEY_ROLLED);
        data.lifetime = tag.getDouble(KEY_LIFETIME);
        data.skinDose = tag.getDouble(KEY_SKIN);
        data.external = tag.getDouble(KEY_EXTERNAL);
        data.internal = tag.getDouble(KEY_INTERNAL);
        data.radioiodine = tag.getDouble(KEY_RADIOIODINE);
        data.doseRate = tag.getDouble(KEY_RATE);
        data.skinRate = tag.getDouble(KEY_SKIN_RATE);
        data.support = tag.getDouble(KEY_SUPPORT);
        data.supportWarm = tag.getDouble(KEY_SUPPORT_WARM);
        data.antibiotic = tag.getDouble(KEY_ANTIBIOTIC);
        data.antiemetic = tag.getDouble(KEY_ANTIEMETIC);
        data.chelation = tag.getDouble(KEY_CHELATION);
        data.iodine = tag.getDouble(KEY_IODINE);
        data.cancerStage = tag.getInt(KEY_CANCER);
        data.cancerClock = tag.getDouble(KEY_CANCER_CLOCK);
        data.cancerStageClock = tag.getDouble(KEY_STAGE_CLOCK);
        data.lastGame = tag.contains(KEY_LAST_GAME) ? tag.getLong(KEY_LAST_GAME) : -1L;
        data.lastDay = tag.contains(KEY_LAST_DAY) ? tag.getLong(KEY_LAST_DAY) : -1L;
        long[] bits = tag.getLongArray(KEY_HISTORY);
        for (int i = 0; i < Math.min(bits.length, data.history.length); i++) {
            data.history[i] = Double.longBitsToDouble(bits[i]);
        }
        data.hourAccumulator = tag.getDouble(KEY_HOUR_ACC);
        data.hourClock = tag.getDouble(KEY_HOUR_CLOCK);
        byte[] stored = tag.getByteArray(KEY_SAMPLES);
        System.arraycopy(stored, 0, data.samples, 0, Math.min(stored.length, data.samples.length));
        data.sampleCount = Mth.clamp(tag.getInt(KEY_SAMPLE_COUNT), 0, SAMPLE_DAYS);
        data.sampleClock = tag.getDouble(KEY_SAMPLE_CLOCK);
        Physiology.Phase[] phases = Physiology.Phase.values();
        data.phase = phases[Mth.clamp(tag.getInt(KEY_PHASE), 0, phases.length - 1)];
        data.flags = tag.getInt(KEY_FLAGS);
        return data;
    }
}
