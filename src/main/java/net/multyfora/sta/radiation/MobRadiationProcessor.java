package net.multyfora.sta.radiation;

import java.util.Collection;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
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

    static final double SICK_DOSE = 1.0D;
    static final double STERILE_DOSE = 2.0D;
    static final double SEVERE_DOSE = 4.0D;
    static final double LETHAL_DOSE = 8.0D;

    private static final double RESISTANT_FACTOR = 0.05D;
    private static final double RECOVERY_HALF_LIFE_DAYS = 3.0D;
    private static final double GRAZING_UPTAKE = 5.0D;
    private static final double MAX_INTERNAL = 100.0D;
    private static final long UNLOADED_AFTER = 4L;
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
        boolean exposed = reading.body() > 0.0D || reading.falloutOutdoor > 0.0D;
        if (!exposed && !tracked(mob)) {
            return;
        }
        MobRadiation data = RadiationRegistry.mobData(mob);
        long game = mob.level().getGameTime();
        long interval = RadiationConfig.mobInterval();
        long delta = data.lastGame < 0L || game - data.lastGame > interval * UNLOADED_AFTER ? interval
                : Math.max(0L, game - data.lastGame);
        data.lastGame = game;
        process(mob, data, delta, reading);
    }

    public static void process(Mob mob, MobRadiation data, long delta, ExposureReading reading) {
        if (delta <= 0L) {
            return;
        }
        double hours = delta / RadiationConfig.radHourTicks();
        double days = (double) delta / RadiationConfig.bioDayTicks();
        if (reading.falloutOutdoor > 0.0D) {
            double uptake = mob instanceof Animal ? GRAZING_UPTAKE : 1.0D;
            data.internal += reading.falloutOutdoor * hours * RadiationConfig.inhalation() * uptake;
        }
        data.internal = Math.min(MAX_INTERNAL, data.internal * Math.pow(0.5D, days / RadiationConfig.internalHalfLife()));
        if (data.internal < 1.0E-4D) {
            data.internal = 0.0D;
        }
        double rate = (reading.body() + data.internal * RadiationConfig.internalCoeff()) * speciesFactor(mob);
        data.dose = data.dose * Math.pow(0.5D, days / RECOVERY_HALF_LIFE_DAYS) + rate * hours;
        if (data.dose < 1.0E-4D) {
            data.dose = 0.0D;
        }
        MobSymptoms.apply(mob, data);
    }

    public static void dose(Mob mob, double gray) {
        if (exempt(mob) || gray <= 0.0D) {
            return;
        }
        RadiationRegistry.mobData(mob).dose += gray * speciesFactor(mob);
    }

    public static void advance(Mob mob, double bioDays, boolean environment) {
        if (exempt(mob)) {
            return;
        }
        MobRadiation data = RadiationRegistry.mobData(mob);
        long remaining = Math.round(bioDays * RadiationConfig.bioDayTicks());
        long step = Math.max(RadiationConfig.mobInterval(), RadiationConfig.bioDayTicks() / 96L);
        do {
            long chunk = Math.max(1L, Math.min(step, remaining));
            process(mob, data, chunk, environment ? RadiationExposure.measure(mob) : new ExposureReading());
            remaining -= chunk;
        } while (remaining > 0L && mob.isAlive());
        data.lastGame = mob.level().getGameTime();
    }

    public static void reset(Mob mob) {
        if (tracked(mob)) {
            RadiationRegistry.mobData(mob).reset();
        }
        MobSymptoms.clearModifiers(mob);
    }

    public static boolean sterile(Mob mob) {
        return !exempt(mob) && tracked(mob) && RadiationRegistry.mobData(mob).dose >= STERILE_DOSE;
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
