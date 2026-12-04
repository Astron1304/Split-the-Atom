package net.multyfora.sta.radiation;

public record SourceSpec(double intensity, RadiationType type, double range, double halfLifeDays,
        boolean contaminates, boolean internal) {

    public static SourceSpec of(double intensity, RadiationType type, double range) {
        return new SourceSpec(intensity, type, range, 0.0D, false, false);
    }

    public SourceSpec dispersible(double halfLifeDays) {
        return new SourceSpec(intensity, type, range, halfLifeDays, true, true);
    }

    public SourceSpec internalOnly() {
        return new SourceSpec(intensity, type, range, halfLifeDays, contaminates, true);
    }
}
