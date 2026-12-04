package net.multyfora.sta.radiation;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public final class FalloutPlume {

    public static final double FIRST_HOUR = 1.0D;

    private static final String KEY_X = "X";
    private static final String KEY_Z = "Z";
    private static final String KEY_START = "Start";
    private static final String KEY_RATE = "Rate";
    private static final String KEY_CORE = "Core";
    private static final String KEY_REACH = "Reach";
    private static final String KEY_WIND = "Wind";
    private static final String KEY_STRETCH = "Stretch";
    private static final String KEY_PHASES = "Phases";
    private static final String KEY_VARIATION = "Variation";
    private static final String KEY_FRACTION = "LongFraction";
    private static final String KEY_HALF_LIFE = "HalfLife";
    private static final String KEY_FALLOFF = "Falloff";
    private static final String KEY_DECAY = "Decay";
    private static final String KEY_ARRIVAL = "Arrival";

    private final double x;
    private final double z;
    private final long startTick;
    private final double referenceRate;
    private final double coreRadius;
    private final double reach;
    private final double windAngle;
    private final double windStretch;
    private final double[] phases;
    private final double variation;
    private final double longFraction;
    private final double halfLifeDays;
    private final double falloff;
    private final double decayExponent;
    private final double arrivalSpeed;

    public FalloutPlume(double x, double z, long startTick, double referenceRate, double coreRadius, double reach,
            double windAngle, double windStretch, double[] phases, double variation, double longFraction,
            double halfLifeDays, double falloff, double decayExponent, double arrivalSpeed) {
        this.x = x;
        this.z = z;
        this.startTick = startTick;
        this.referenceRate = referenceRate;
        this.coreRadius = Math.max(coreRadius, 0.5D);
        this.reach = Math.max(reach, this.coreRadius * 1.5D);
        this.windAngle = windAngle;
        this.windStretch = Math.max(windStretch, 1.0D);
        this.phases = phases;
        this.variation = variation;
        this.longFraction = Mth.clamp(longFraction, 0.0D, 1.0D);
        this.halfLifeDays = Math.max(halfLifeDays, 0.001D);
        this.falloff = falloff;
        this.decayExponent = decayExponent;
        this.arrivalSpeed = Math.max(arrivalSpeed, 0.0D);
    }

    public static FalloutPlume burst(double x, double z, long tick, double power, double fireballHeightRatio,
            RandomSource random) {
        double scale = Math.cbrt(power);
        double contact = Mth.clamp(1.0D - fireballHeightRatio, 0.0D, 1.0D);
        double surface = 0.25D + 0.75D * contact;
        double yield = Mth.clamp(Math.pow(power / 15.0D, 0.2D), 0.5D, 2.0D);
        double core = 7.0D * scale;
        double reach = 120.0D * scale * RadiationConfig.falloutRadius();
        double stretch = 1.0D + (RadiationConfig.falloutWind() - 1.0D) * (0.5D + 0.5D * random.nextDouble());
        double[] phases = {random.nextDouble() * Math.PI * 2.0D, random.nextDouble() * Math.PI * 2.0D,
                random.nextDouble() * Math.PI * 2.0D};
        return new FalloutPlume(x, z, tick, RadiationConfig.falloutReference() * yield * surface, core, reach,
                random.nextDouble() * Math.PI * 2.0D, stretch, phases, RadiationConfig.falloutLobes(),
                RadiationConfig.falloutLongFraction(), RadiationConfig.falloutLongHalfLife(),
                RadiationConfig.falloutFalloff(), RadiationConfig.falloutDecay(), RadiationConfig.falloutArrival());
    }

    public static FalloutPlume spill(double x, double z, long tick, double referenceRate, double radius,
            double halfLifeDays, RandomSource random) {
        double[] phases = {random.nextDouble() * Math.PI * 2.0D, random.nextDouble() * Math.PI * 2.0D,
                random.nextDouble() * Math.PI * 2.0D};
        return new FalloutPlume(x, z, tick, referenceRate, Math.max(1.0D, radius * 0.3D), radius, 0.0D, 1.0D,
                phases, 0.15D, 1.0D, halfLifeDays, 2.0D, 1.0D, 0.0D);
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    public long startTick() {
        return startTick;
    }

    public double reach() {
        return reach * windStretch;
    }

    public double coreRadius() {
        return coreRadius;
    }

    public double referenceRate() {
        return referenceRate;
    }

    public double decay(long gameTime) {
        return decay(gameTime, RadiationConfig.radHourTicks());
    }

    public double decay(long gameTime, double hourTicks) {
        double hours = Math.max((gameTime - startTick) / hourTicks, FIRST_HOUR);
        double days = hours / 24.0D;
        double power = Math.pow(hours / FIRST_HOUR, -decayExponent);
        double slow = Math.pow(0.5D, days / halfLifeDays);
        return (1.0D - longFraction) * power + longFraction * slow;
    }

    public double peakRate(long gameTime) {
        return referenceRate * RadiationConfig.falloutIntensity() * decay(gameTime) * (1.0D + variation);
    }

    public double rateAt(double px, double pz, long gameTime) {
        return rateAt(px, pz, gameTime, RadiationConfig.falloutIntensity(), RadiationConfig.radHourTicks());
    }

    public double arrivalHours(double distance) {
        return arrivalSpeed <= 0.0D ? 0.0D : 0.05D + distance / arrivalSpeed;
    }

    public double landed(double distance, double hoursSince) {
        double arrival = arrivalHours(distance);
        if (arrival <= 0.0D) {
            return 1.0D;
        }
        double t = Mth.clamp((hoursSince - 0.6D * arrival) / (0.8D * arrival + 0.05D), 0.0D, 1.0D);
        return t * t * (3.0D - 2.0D * t);
    }

    public double settling(double px, double pz, long gameTime, double hourTicks) {
        if (arrivalSpeed <= 0.0D) {
            return 0.0D;
        }
        double distance = Math.sqrt((px - x) * (px - x) + (pz - z) * (pz - z));
        if (distance >= reach()) {
            return 0.0D;
        }
        double hours = (gameTime - startTick) / hourTicks;
        double arrival = arrivalHours(distance);
        double t = (hours - 0.6D * arrival) / (0.8D * arrival + 0.05D);
        if (t <= 0.0D || t >= 1.6D) {
            return 0.0D;
        }
        return t < 1.0D ? Math.sin(t * Math.PI * 0.5D) : 1.0D - (t - 1.0D) / 0.6D;
    }

    public double rateAt(double px, double pz, long gameTime, double intensity, double hourTicks) {
        double spatial = spatial(px, pz);
        if (spatial <= 0.0D) {
            return 0.0D;
        }
        double distance = Math.sqrt((px - x) * (px - x) + (pz - z) * (pz - z));
        double landed = landed(distance, (gameTime - startTick) / hourTicks);
        if (landed <= 0.0D) {
            return 0.0D;
        }
        return referenceRate * intensity * spatial * decay(gameTime, hourTicks) * landed;
    }

    public double peakRateAt(double px, double pz, double intensity) {
        return referenceRate * intensity * spatial(px, pz);
    }

    public double windAngle() {
        return windAngle;
    }

    private double spatial(double px, double pz) {
        double dx = px - x;
        double dz = pz - z;
        double distSq = dx * dx + dz * dz;
        double outer = reach * windStretch;
        if (distSq >= outer * outer) {
            return 0.0D;
        }
        double distance = Math.sqrt(distSq);
        double angle = Math.atan2(dz, dx);
        double stretch = 1.0D + (windStretch - 1.0D) * 0.5D * (1.0D + Math.cos(angle - windAngle));
        double effective = distance / stretch;
        if (effective >= reach) {
            return 0.0D;
        }
        double ratio = effective / reach;
        double window = (1.0D - ratio * ratio);
        window *= window;
        double falling = Math.pow(coreRadius / Math.max(effective, coreRadius), falloff);
        double lobe = 1.0D + variation * (0.5D * Math.sin(3.0D * angle + phases[0])
                + 0.3D * Math.sin(5.0D * angle + phases[1]) + 0.2D * Math.sin(2.0D * angle + phases[2]));
        return falling * window * lobe;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble(KEY_X, x);
        tag.putDouble(KEY_Z, z);
        tag.putLong(KEY_START, startTick);
        tag.putDouble(KEY_RATE, referenceRate);
        tag.putDouble(KEY_CORE, coreRadius);
        tag.putDouble(KEY_REACH, reach);
        tag.putDouble(KEY_WIND, windAngle);
        tag.putDouble(KEY_STRETCH, windStretch);
        tag.putDouble(KEY_VARIATION, variation);
        tag.putDouble(KEY_FRACTION, longFraction);
        tag.putDouble(KEY_HALF_LIFE, halfLifeDays);
        tag.putDouble(KEY_FALLOFF, falloff);
        tag.putDouble(KEY_DECAY, decayExponent);
        tag.putDouble(KEY_ARRIVAL, arrivalSpeed);
        tag.putDouble(KEY_PHASES + "0", phases[0]);
        tag.putDouble(KEY_PHASES + "1", phases[1]);
        tag.putDouble(KEY_PHASES + "2", phases[2]);
        return tag;
    }

    public static FalloutPlume load(CompoundTag tag) {
        double[] phases = {tag.getDouble(KEY_PHASES + "0"), tag.getDouble(KEY_PHASES + "1"),
                tag.getDouble(KEY_PHASES + "2")};
        return new FalloutPlume(tag.getDouble(KEY_X), tag.getDouble(KEY_Z), tag.getLong(KEY_START),
                tag.getDouble(KEY_RATE), tag.getDouble(KEY_CORE), tag.getDouble(KEY_REACH), tag.getDouble(KEY_WIND),
                tag.getDouble(KEY_STRETCH), phases, tag.getDouble(KEY_VARIATION), tag.getDouble(KEY_FRACTION),
                tag.getDouble(KEY_HALF_LIFE), tag.getDouble(KEY_FALLOFF), tag.getDouble(KEY_DECAY),
                tag.getDouble(KEY_ARRIVAL));
    }
}
