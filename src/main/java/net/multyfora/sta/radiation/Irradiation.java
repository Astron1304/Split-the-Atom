package net.multyfora.sta.radiation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public record Irradiation(float shortLived, float longLived, long stamp) {

    public static final Codec<Irradiation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.fieldOf("short").forGetter(Irradiation::shortLived),
            Codec.FLOAT.fieldOf("long").forGetter(Irradiation::longLived),
            Codec.LONG.fieldOf("stamp").forGetter(Irradiation::stamp)).apply(instance, Irradiation::new));

    public static final StreamCodec<io.netty.buffer.ByteBuf, Irradiation> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Irradiation::shortLived,
            ByteBufCodecs.FLOAT, Irradiation::longLived,
            ByteBufCodecs.VAR_LONG, Irradiation::stamp,
            Irradiation::new);

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SplittheAtom.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Irradiation>> COMPONENT =
            COMPONENTS.registerComponentType("irradiation", builder -> builder
                    .persistent(CODEC)
                    .networkSynchronized(STREAM_CODEC));

    public static final Irradiation FRESH = new Irradiation(0.0F, 0.0F, 0L);

    private static final double SHORT_DAYS = 0.6D;
    private static final double LONG_DAYS = 400.0D;
    private static final double LONG_BUILD_DAYS = 30.0D;
    private static final double SHORT_GRAY = 2.0D;
    private static final double LONG_GRAY = 0.4D;
    private static final double FORGET = 1.0E-5D;

    public Irradiation decayed(long now) {
        double days = Math.max(0L, now - stamp) / (double) RadiationConfig.bioDayTicks();
        if (days <= 0.0D) {
            return this;
        }
        double s = shortLived * Math.exp(-days / SHORT_DAYS);
        double l = longLived * Math.exp(-days / LONG_DAYS);
        return new Irradiation((float) (s < FORGET ? 0.0D : s), (float) (l < FORGET ? 0.0D : l), now);
    }

    public Irradiation irradiate(double fraction, long ticks, long now) {
        Irradiation base = decayed(now);
        double days = ticks / (double) RadiationConfig.bioDayTicks();
        double f = Math.max(0.0D, fraction);
        double s = f + (base.shortLived - f) * Math.exp(-days / SHORT_DAYS);
        double l = base.longLived + f * days / LONG_BUILD_DAYS;
        return new Irradiation((float) s, (float) l, now);
    }

    public double grayPerHour(long now) {
        Irradiation current = decayed(now);
        return SHORT_GRAY * current.shortLived + LONG_GRAY * current.longLived;
    }

    public double shortGray(long now) {
        return SHORT_GRAY * decayed(now).shortLived;
    }

    public double longGray(long now) {
        return LONG_GRAY * decayed(now).longLived;
    }

    public Irradiation scaled(double factor) {
        return new Irradiation((float) (shortLived * factor), (float) (longLived * factor), stamp);
    }

    public boolean spent() {
        return longLived > 0.05F;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Short", shortLived);
        tag.putFloat("Long", longLived);
        tag.putLong("Stamp", stamp);
        return tag;
    }

    public static Irradiation load(CompoundTag tag) {
        return new Irradiation(tag.getFloat("Short"), tag.getFloat("Long"), tag.getLong("Stamp"));
    }

    public static Irradiation of(ItemStack stack) {
        return stack.getOrDefault(COMPONENT.get(), FRESH);
    }
}
