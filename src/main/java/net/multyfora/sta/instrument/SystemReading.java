package net.multyfora.sta.instrument;

import java.util.Arrays;

import org.jetbrains.annotations.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class SystemReading {

    private static final String KEY_KIND = "Kind";
    private static final String KEY_VALUES = "Values";
    private static final String KEY_MIN = "Min";
    private static final String KEY_MAX = "Max";
    private static final String KEY_ALARMS = "Alarms";

    private final SystemKind kind;
    private final float[] values;
    private final float[] min;
    private final float[] max;
    private final long alarms;

    private SystemReading(SystemKind kind, float[] values, float[] min, float[] max, long alarms) {
        this.kind = kind;
        this.values = values;
        this.min = min;
        this.max = max;
        this.alarms = alarms;
    }

    public static Builder builder(SystemKind kind) {
        return new Builder(kind);
    }

    public SystemKind kind() {
        return kind;
    }

    public boolean has(Channel channel) {
        return kind.channels().contains(channel);
    }

    public float value(Channel channel) {
        int i = kind.channels().indexOf(channel);
        return i < 0 ? 0.0F : values[i];
    }

    public float min(Channel channel) {
        int i = kind.channels().indexOf(channel);
        return i < 0 ? 0.0F : min[i];
    }

    public float max(Channel channel) {
        int i = kind.channels().indexOf(channel);
        return i < 0 ? 1.0F : max[i];
    }

    public float fraction(Channel channel) {
        float lo = min(channel);
        float span = max(channel) - lo;
        return span <= 0.0F ? 0.0F : Math.max(0.0F, Math.min(1.0F, (value(channel) - lo) / span));
    }

    public String format(Channel channel) {
        return channel.unit().format(value(channel));
    }

    public boolean active(Alarm alarm) {
        int i = kind.alarms().indexOf(alarm);
        return i >= 0 && (alarms & 1L << i) != 0;
    }

    public boolean anyFault() {
        for (Alarm alarm : kind.alarms()) {
            if (alarm.lamp().fault() && active(alarm)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    public Alarm worst() {
        Alarm found = null;
        for (Alarm alarm : kind.alarms()) {
            if (active(alarm) && (found == null || alarm.lamp().ordinal() < found.lamp().ordinal())) {
                found = alarm;
            }
        }
        return found;
    }

    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY_KIND, kind.id());
        tag.putIntArray(KEY_VALUES, bits(values));
        tag.putIntArray(KEY_MIN, bits(min));
        tag.putIntArray(KEY_MAX, bits(max));
        tag.putLong(KEY_ALARMS, alarms);
        return tag;
    }

    @Nullable
    public static SystemReading read(CompoundTag tag) {
        if (!tag.contains(KEY_KIND, Tag.TAG_STRING)) {
            return null;
        }
        SystemKind kind;
        try {
            kind = SystemKind.valueOf(tag.getString(KEY_KIND).toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
        int n = kind.channels().size();
        return new SystemReading(kind, floats(tag.getIntArray(KEY_VALUES), n), floats(tag.getIntArray(KEY_MIN), n),
                floats(tag.getIntArray(KEY_MAX), n), tag.getLong(KEY_ALARMS));
    }

    public boolean sameAs(@Nullable SystemReading other) {
        return other != null && kind == other.kind && alarms == other.alarms && Arrays.equals(values, other.values)
                && Arrays.equals(max, other.max) && Arrays.equals(min, other.min);
    }

    private static int[] bits(float[] floats) {
        int[] out = new int[floats.length];
        for (int i = 0; i < floats.length; i++) {
            out[i] = Float.floatToIntBits(floats[i]);
        }
        return out;
    }

    private static float[] floats(int[] bits, int n) {
        float[] out = new float[n];
        for (int i = 0; i < Math.min(n, bits.length); i++) {
            out[i] = Float.intBitsToFloat(bits[i]);
        }
        return out;
    }

    public static final class Builder {

        private final SystemKind kind;
        private final float[] values;
        private final float[] min;
        private final float[] max;
        private long alarms;

        private Builder(SystemKind kind) {
            this.kind = kind;
            int n = kind.channels().size();
            values = new float[n];
            min = new float[n];
            max = new float[n];
            Arrays.fill(max, 1.0F);
        }

        public Builder value(Channel channel, double value, double top) {
            return value(channel, value, 0.0D, top);
        }

        public Builder value(Channel channel, double value, double bottom, double top) {
            int i = kind.channels().indexOf(channel);
            if (i >= 0) {
                values[i] = round(value);
                min[i] = (float) bottom;
                max[i] = (float) Math.max(top, bottom + 1.0E-3D);
            }
            return this;
        }

        public Builder alarm(Alarm alarm, boolean active) {
            int i = kind.alarms().indexOf(alarm);
            if (i >= 0 && active) {
                alarms |= 1L << i;
            }
            return this;
        }

        public SystemReading build() {
            return new SystemReading(kind, values, min, max, alarms);
        }

        private static float round(double value) {
            double magnitude = Math.abs(value);
            double step = magnitude >= 1000.0D ? 1.0D : magnitude >= 10.0D ? 0.1D : 0.01D;
            return (float) (Math.round(value / step) * step);
        }
    }
}
