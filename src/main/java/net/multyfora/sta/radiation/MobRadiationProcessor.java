package net.multyfora.sta.radiation;

import java.util.Collection;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

public final class MobRadiationProcessor {

    public static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_immune"));
    public static final TagKey<EntityType<?>> RESISTANT = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_resistant"));

    private static final double RESISTANT_FACTOR = 0.05D;
    private static final double GRAZING_UPTAKE = 5.0D;
    private static final double MAX_INTERNAL = 100.0D;
    private static final long MAX_SLEEP_SKIP = 24000L;
    private static final long UNLOADED_AFTER = 4L;
    private static final double STERILE_DOSE = 3.5D;
    private static final double STERILE_MARROW = 0.5D;
    private static final double MEAT_SHARE = 0.5D;
    private static final double MAX_MEAT = 1.0D;

    private MobRadiationProcessor() {
    }

    public static boolean exempt(Mob mob) {
        return !RadiationConfig.enabled() || !RadiationConfig.affectMobs() || !mob.isAlive() || mob.isInvulnerable()
                || mob.getType().is(IMMUNE);
    }

    public static double speciesFactor(Mob mob) {
        return mob.getType().is(RESISTANT) ? RESISTANT_FACTOR : 1.0D;
    }

    public static boolean tracked(Mob mob) {
        return mob.hasData(RadiationRegistry.MOB.get());
    }

    public static void tick(Mob mob) {
        if (exempt(mob)) {
            return;
        }
        ExposureReading reading = RadiationExposure.measure(mob);
        boolean exposed = reading.body() > 0.0D || reading.skin > 0.0D || reading.falloutOutdoor > 0.0D;
        if (!exposed && !tracked(mob)) {
            return;
        }
        MobRadiation data = RadiationRegistry.mobData(mob);
        long delta = elapsed(mob, data);
        if (delta > 0L) {
            process(mob, data, delta, reading);
        }
    }

    static long elapsed(Mob mob, MobRadiation data) {
        ServerLevel level = (ServerLevel) mob.level();
        long game = level.getGameTime();
        long day = level.getDayTime();
        long interval = RadiationConfig.mobInterval();
        long delta;
        if (data.lastGame < 0L) {
            delta = interval;
        } else {
            long gameDelta = Math.max(0L, game - data.lastGame);
            if (gameDelta > interval * UNLOADED_AFTER) {
                delta = interval;
            } else {
                long skipped = Math.max(0L, day - data.lastDay - gameDelta);
                delta = gameDelta + Math.min(skipped, MAX_SLEEP_SKIP);
            }
        }
        data.lastGame = game;
        data.lastDay = day;
        return delta;
    }

    public static void process(Mob mob, MobRadiation data, long delta, ExposureReading reading) {
        if (delta <= 0L) {
            return;
        }
        data.roll(mob.getRandom(), speciesFactor(mob));
        double hours = delta / RadiationConfig.radHourTicks();
        double days = (double) delta / RadiationConfig.bioDayTicks();

        double body = reading.body() + data.internal * RadiationConfig.internalCoeff();
        double skin = reading.skin + body;
        data.doseRate = body;
        double bodyDose = body * hours;
        double skinDose = skin * hours;
        data.lifetime += bodyDose;
        data.skinDose += skinDose;

        data.body.step(bodyDose + data.pendingBody, skinDose + data.pendingSkin, days, data.care());
        data.pendingBody = 0.0D;
        data.pendingSkin = 0.0D;

        intake(mob, data, reading, hours, days);
        MobSymptoms.apply(mob, data, delta);
        if (data.body.dead()) {
            MobSymptoms.die(mob);
        }
    }

    private static void intake(Mob mob, MobRadiation data, ExposureReading reading, double hours, double days) {
        double outdoor = reading.falloutOutdoor;
        if (outdoor > 0.0D) {
            double uptake = mob instanceof Animal ? GRAZING_UPTAKE : 1.0D;
            data.internal += outdoor * hours * RadiationConfig.inhalation() * uptake;
        }
        data.internal *= Math.pow(0.5D, days / RadiationConfig.internalHalfLife());
        data.internal = Math.min(data.internal, MAX_INTERNAL);
        if (data.internal < 1.0E-4D) {
            data.internal = 0.0D;
        }
    }

    public static void dose(Mob mob, double gray) {
        if (exempt(mob) || gray <= 0.0D) {
            return;
        }
        MobRadiation data = RadiationRegistry.mobData(mob);
        data.roll(mob.getRandom(), speciesFactor(mob));
        data.addAcuteDose(gray, gray);
    }

    public static void advance(Mob mob, double bioDays, boolean environment) {
        if (exempt(mob)) {
            return;
        }
        MobRadiation data = RadiationRegistry.mobData(mob);
        long remaining = Math.round(bioDays * RadiationConfig.bioDayTicks());
        long step = Math.max(RadiationConfig.mobInterval(), RadiationConfig.bioDayTicks() / 96L);
        while (remaining > 0L && mob.isAlive()) {
            long chunk = Math.min(step, remaining);
            process(mob, data, chunk, environment ? RadiationExposure.measure(mob) : new ExposureReading());
            remaining -= chunk;
        }
        data.lastGame = mob.level().getGameTime();
        data.lastDay = mob.level().getDayTime();
    }

    public static void reset(Mob mob) {
        if (tracked(mob)) {
            RadiationRegistry.mobData(mob).reset();
        }
        MobSymptoms.clearModifiers(mob);
    }

    public static boolean sterile(Mob mob) {
        if (exempt(mob) || !tracked(mob)) {
            return false;
        }
        MobRadiation data = RadiationRegistry.mobData(mob);
        return data.lifetime * data.body.sensitivity >= STERILE_DOSE || data.body.stem < STERILE_MARROW;
    }

    public static void contaminateDrops(Mob mob, Collection<ItemEntity> drops) {
        if (!RadiationConfig.enabled() || !tracked(mob)) {
            return;
        }
        double amount = Math.min(MAX_MEAT, RadiationRegistry.mobData(mob).internal * MEAT_SHARE);
        if (amount < Contamination.MINIMUM) {
            return;
        }
        for (ItemEntity drop : drops) {
            ItemStack stack = drop.getItem();
            if (stack.has(DataComponents.FOOD)) {
                Contamination.add(stack, amount);
            }
        }
    }
}
