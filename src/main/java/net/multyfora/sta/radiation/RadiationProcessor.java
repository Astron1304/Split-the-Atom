package net.multyfora.sta.radiation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class RadiationProcessor {

    private static final long MAX_ELAPSED = 72000L;
    private static final long MAX_SLEEP_SKIP = 24000L;
    private static final double HOT_WATER = 0.05D;
    private static final double MAX_EXTERNAL = 200.0D;
    private static final double MAX_INTERNAL = 100.0D;
    private static final double IODINE_HALF_DAYS = 8.0D;
    private static final double IODIDE_BLOCK = 0.9D;
    private static final double CANCER_STAGE_DAYS = 12.0D;

    private RadiationProcessor() {
    }

    public static boolean exempt(ServerPlayer player) {
        return !RadiationConfig.enabled() || !player.isAlive()
                || (!RadiationConfig.affectCreative() && (player.isCreative() || player.isSpectator()));
    }

    public static long elapsed(ServerPlayer player, PlayerRadiation data) {
        ServerLevel level = player.serverLevel();
        long game = level.getGameTime();
        long day = level.getDayTime();
        long delta = 0L;
        if (data.lastGame >= 0L) {
            long gameDelta = Math.max(0L, game - data.lastGame);
            long dayDelta = Math.max(0L, day - data.lastDay);
            delta = Math.min(MAX_ELAPSED, Math.max(gameDelta, Math.min(dayDelta, MAX_SLEEP_SKIP)));
        }
        data.lastGame = game;
        data.lastDay = day;
        return delta;
    }

    public static void tick(ServerPlayer player) {
        if (exempt(player)) {
            return;
        }
        PlayerRadiation data = RadiationRegistry.data(player);
        data.rollSensitivity(player.getRandom());
        long delta = elapsed(player, data);
        if (delta > 0L) {
            process(player, data, delta);
        }
    }

    public static void sample(ServerPlayer player, PlayerRadiation data) {
        ExposureReading reading = RadiationExposure.measure(player);
        data.ambientRate = reading.detector();
    }

    public static void process(ServerPlayer player, long delta) {
        process(player, RadiationRegistry.data(player), delta);
    }

    public static void process(ServerPlayer player, PlayerRadiation data, long delta) {
        if (delta > 0L) {
            process(player, data, delta, RadiationExposure.measure(player));
        }
    }

    public static void process(ServerPlayer player, PlayerRadiation data, long delta, ExposureReading reading) {
        if (delta <= 0L) {
            return;
        }
        RandomSource random = player.getRandom();
        double hours = delta / RadiationConfig.radHourTicks();
        double days = (double) delta / RadiationConfig.bioDayTicks();

        double internalRate = (data.internal + data.radioiodine) * RadiationConfig.internalCoeff();
        double body = reading.body() + data.external * RadiationConfig.externalGamma() + internalRate;
        double skin = reading.skin + data.external * RadiationConfig.externalBeta() + body;
        data.doseRate = body;
        data.skinRate = skin;
        data.ambientRate = reading.detector();

        double bodyDose = body * hours;
        double skinDose = skin * hours;
        data.lifetime += bodyDose;
        data.skinDose += skinDose;
        data.hourAccumulator += bodyDose;
        data.rollHours(hours);

        tickTreatments(data, delta);
        data.body.step(bodyDose + data.pendingBody, skinDose + data.pendingSkin, days, data.care());
        data.pendingBody = 0.0D;
        data.pendingSkin = 0.0D;
        data.sampleDays(days);

        updateContamination(player, data, reading, hours, days, delta);
        updateCancer(data, random, delta, days);

        Physiology.Phase previous = data.phase;
        data.phase = data.body.phase(previous);
        RadiationSymptoms.apply(player, data, delta, previous);
        data.dirty = true;
        if (data.body.dead()) {
            RadiationSymptoms.die(player);
        }
    }

    private static void updateContamination(ServerPlayer player, PlayerRadiation data, ExposureReading reading,
            double hours, double days, long delta) {
        double outdoor = reading.falloutOutdoor;
        boolean wet = player.isInWaterOrRain();
        boolean hotWater = wet && outdoor > HOT_WATER;
        if (outdoor > 0.0D) {
            double deposit = outdoor * hours * RadiationConfig.skinDeposit() * (hotWater ? 1.5D : 1.0D);
            double reachesSkin = deposit;
            for (EquipmentSlot slot : ProtectiveGear.BODY) {
                ItemStack stack = player.getItemBySlot(slot);
                if (stack.isEmpty()) {
                    continue;
                }
                double caught = deposit * ProtectiveGear.coverage(slot) * ProtectiveGear.catches(stack);
                Contamination.add(stack, caught);
                reachesSkin -= caught;
            }
            data.external += Math.max(0.0D, reachesSkin);

            double inhaled = outdoor * hours * RadiationConfig.inhalation()
                    * ProtectiveGear.inhalation(player.getItemBySlot(EquipmentSlot.HEAD));
            double iodineShare = Math.min(1.0D, RadiationConfig.iodineShare() * reading.falloutFreshness);
            double blocked = data.iodine > 0.0D ? Math.min(1.0D, IODIDE_BLOCK * RadiationConfig.treatmentEffect())
                    : 0.0D;
            data.radioiodine += inhaled * iodineShare * (1.0D - blocked);
            data.internal += inhaled * (1.0D - iodineShare);
        }
        data.external *= Math.exp(-RadiationConfig.externalShed() * hours);
        if (wet && !hotWater) {
            double kept = Math.pow(1.0D - RadiationConfig.washRate(), delta / 20.0D);
            data.external *= kept;
            for (EquipmentSlot slot : ProtectiveGear.BODY) {
                Contamination.scale(player.getItemBySlot(slot), kept);
            }
        }
        double boost = data.chelation > 0.0D
                ? 1.0D + (RadiationConfig.chelationBoost() - 1.0D) * RadiationConfig.treatmentEffect() : 1.0D;
        data.internal *= Math.pow(0.5D, days * boost / RadiationConfig.internalHalfLife());
        data.radioiodine *= Math.pow(0.5D, days / IODINE_HALF_DAYS);
        data.external = Math.min(data.external, MAX_EXTERNAL);
        data.internal = Math.min(data.internal, MAX_INTERNAL);
        if (data.external < 1.0E-4D) {
            data.external = 0.0D;
        }
        if (data.internal < 1.0E-4D) {
            data.internal = 0.0D;
        }
        if (data.radioiodine < 1.0E-4D) {
            data.radioiodine = 0.0D;
        }
    }

    private static void tickTreatments(PlayerRadiation data, long delta) {
        data.support = Math.max(0.0D, data.support - delta);
        if (data.support > 0.0D) {
            double warmup = RadiationConfig.marrowWarmupDays() * RadiationConfig.bioDayTicks();
            data.supportWarm = Math.min(data.supportWarm + delta, warmup);
        } else {
            data.supportWarm = 0.0D;
        }
        data.antibiotic = Math.max(0.0D, data.antibiotic - delta);
        data.antiemetic = Math.max(0.0D, data.antiemetic - delta);
        data.chelation = Math.max(0.0D, data.chelation - delta);
        data.iodine = Math.max(0.0D, data.iodine - delta);
    }

    private static void updateCancer(PlayerRadiation data, RandomSource random, long delta, double days) {
        if (!RadiationConfig.cancerEnabled()) {
            return;
        }
        if (data.cancerStage == 0) {
            if (data.lifetime < PlayerRadiation.CANCER_FLOOR) {
                return;
            }
            data.cancerClock += delta;
            if (data.cancerClock >= RadiationConfig.cancerLatency() * RadiationConfig.bioDayTicks()) {
                double hazard = data.lifetime * RadiationConfig.cancerRisk() / RadiationConfig.cancerWindow();
                if (random.nextDouble() < 1.0D - Math.exp(-hazard * days)) {
                    data.cancerStage = 1;
                    data.cancerStageClock = 0.0D;
                }
            }
        } else if (data.cancerStage < 3) {
            data.cancerStageClock += delta;
            if (data.cancerStageClock >= CANCER_STAGE_DAYS * RadiationConfig.bioDayTicks()) {
                data.cancerStage++;
                data.cancerStageClock = 0.0D;
            }
        }
    }

    public static void advance(ServerPlayer player, double bioDays) {
        advance(player, bioDays, true);
    }

    public static void advance(ServerPlayer player, double bioDays, boolean environment) {
        PlayerRadiation data = RadiationRegistry.data(player);
        data.rollSensitivity(player.getRandom());
        long remaining = Math.round(bioDays * RadiationConfig.bioDayTicks());
        long step = Math.max(RadiationConfig.interval(), RadiationConfig.bioDayTicks() / 96L);
        while (remaining > 0L && player.isAlive()) {
            long chunk = Math.min(step, remaining);
            if (environment) {
                process(player, data, chunk);
            } else {
                process(player, data, chunk, new ExposureReading());
            }
            remaining -= chunk;
        }
    }
}
