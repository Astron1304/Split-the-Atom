package net.multyfora.sta.radiation;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public final class MobRadiation {

    public static final Codec<MobRadiation> CODEC = CompoundTag.CODEC.xmap(MobRadiation::fromTag,
            MobRadiation::toTag);

    private static final String KEY_BODY = "Body";
    private static final String KEY_LIFETIME = "Lifetime";
    private static final String KEY_SKIN = "SkinDose";
    private static final String KEY_INTERNAL = "Internal";
    private static final String KEY_RATE = "Rate";
    private static final String KEY_ROLLED = "Rolled";
    private static final String KEY_LAST_GAME = "LastGame";
    private static final String KEY_LAST_DAY = "LastDay";

    public final Physiology body = new Physiology();

    public double lifetime;
    public double skinDose;
    public double internal;
    public double doseRate;
    public boolean rolled;
    public long lastGame = -1L;
    public long lastDay = -1L;

    public transient double pendingBody;
    public transient double pendingSkin;
    public transient long bleedUntil;
    public transient long collapseUntil;

    public boolean pristine() {
        return lifetime <= 0.0D && skinDose <= 0.0D && internal <= 0.0D && body.pristine()
                && pendingBody <= 0.0D && pendingSkin <= 0.0D;
    }

    public void roll(RandomSource random, double speciesFactor) {
        if (rolled) {
            return;
        }
        rolled = true;
        double spread = RadiationConfig.sensitivitySpread();
        body.sensitivity = Mth.clamp(1.0D + random.nextGaussian() * spread, 0.6D, 1.5D) * speciesFactor;
    }

    public void addAcuteDose(double gray, double skinGray) {
        pendingBody += Math.max(0.0D, gray);
        pendingSkin += Math.max(0.0D, skinGray);
        lifetime += Math.max(0.0D, gray);
        skinDose += Math.max(0.0D, skinGray);
    }

    public void reset() {
        body.reset();
        lifetime = 0.0D;
        skinDose = 0.0D;
        internal = 0.0D;
        doseRate = 0.0D;
        rolled = false;
        lastGame = -1L;
        lastDay = -1L;
        pendingBody = 0.0D;
        pendingSkin = 0.0D;
        bleedUntil = 0L;
        collapseUntil = 0L;
    }

    public Physiology.Care care() {
        return new Physiology.Care(0.0D, false, false, RadiationConfig.treatmentEffect(),
                RadiationConfig.recoveryRate(), RadiationConfig.infectionChance());
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.put(KEY_BODY, body.save());
        tag.putDouble(KEY_LIFETIME, lifetime);
        tag.putDouble(KEY_SKIN, skinDose);
        tag.putDouble(KEY_INTERNAL, internal);
        tag.putDouble(KEY_RATE, doseRate);
        tag.putBoolean(KEY_ROLLED, rolled);
        tag.putLong(KEY_LAST_GAME, lastGame);
        tag.putLong(KEY_LAST_DAY, lastDay);
        return tag;
    }

    public static MobRadiation fromTag(CompoundTag tag) {
        MobRadiation data = new MobRadiation();
        data.body.load(tag.getCompound(KEY_BODY));
        data.lifetime = tag.getDouble(KEY_LIFETIME);
        data.skinDose = tag.getDouble(KEY_SKIN);
        data.internal = tag.getDouble(KEY_INTERNAL);
        data.doseRate = tag.getDouble(KEY_RATE);
        data.rolled = tag.getBoolean(KEY_ROLLED);
        data.lastGame = tag.contains(KEY_LAST_GAME) ? tag.getLong(KEY_LAST_GAME) : -1L;
        data.lastDay = tag.contains(KEY_LAST_DAY) ? tag.getLong(KEY_LAST_DAY) : -1L;
        return data;
    }
}
