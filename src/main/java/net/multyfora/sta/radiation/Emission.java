package net.multyfora.sta.radiation;

public final class Emission {

    private final double[] values = new double[RadiationType.values().length];
    private double range;
    private boolean contaminates;
    private boolean internal;
    private double halfLifeDays;

    public void add(RadiationType type, double intensity, double range) {
        if (intensity <= 0.0D) {
            return;
        }
        values[type.ordinal()] += intensity;
        this.range = Math.max(this.range, range);
    }

    public void add(SourceSpec spec, double multiplier) {
        add(spec.type(), spec.intensity() * multiplier, spec.range());
        contaminates |= spec.contaminates();
        internal |= spec.internal();
        halfLifeDays = Math.max(halfLifeDays, spec.halfLifeDays());
    }

    public void merge(Emission other, double multiplier) {
        for (RadiationType type : RadiationType.values()) {
            add(type, other.get(type) * multiplier, other.range);
        }
        contaminates |= other.contaminates;
        internal |= other.internal;
        halfLifeDays = Math.max(halfLifeDays, other.halfLifeDays);
    }

    public double get(RadiationType type) {
        return values[type.ordinal()];
    }

    public double total() {
        double sum = 0.0D;
        for (double value : values) {
            sum += value;
        }
        return sum;
    }

    public boolean isEmpty() {
        return total() <= 0.0D;
    }

    public double range() {
        return range;
    }

    public boolean contaminates() {
        return contaminates;
    }

    public boolean internal() {
        return internal;
    }

    public double halfLifeDays() {
        return halfLifeDays;
    }
}
