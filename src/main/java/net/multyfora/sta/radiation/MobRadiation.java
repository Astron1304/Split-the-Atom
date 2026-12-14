package net.multyfora.sta.radiation;

import com.mojang.serialization.Codec;

import net.minecraft.nbt.CompoundTag;

public final class MobRadiation {

    public static final Codec<MobRadiation> CODEC = CompoundTag.CODEC.xmap(MobRadiation::fromTag,
            MobRadiation::toTag);

    private static final String KEY_DOSE = "Dose";
    private static final String KEY_INTERNAL = "Internal";
    private static final String KEY_LAST_GAME = "LastGame";

    public double dose;
    public double internal;
    public long lastGame = -1L;

    public boolean pristine() {
        return dose <= 0.0D && internal <= 0.0D;
    }

    public void reset() {
        dose = 0.0D;
        internal = 0.0D;
        lastGame = -1L;
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble(KEY_DOSE, dose);
        tag.putDouble(KEY_INTERNAL, internal);
        tag.putLong(KEY_LAST_GAME, lastGame);
        return tag;
    }

    public static MobRadiation fromTag(CompoundTag tag) {
        MobRadiation data = new MobRadiation();
        data.dose = tag.getDouble(KEY_DOSE);
        data.internal = tag.getDouble(KEY_INTERNAL);
        data.lastGame = tag.contains(KEY_LAST_GAME) ? tag.getLong(KEY_LAST_GAME) : -1L;
        return data;
    }
}
