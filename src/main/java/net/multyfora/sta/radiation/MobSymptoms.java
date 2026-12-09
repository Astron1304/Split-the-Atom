package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import org.joml.Vector3f;

public final class MobSymptoms {

    private static final ResourceLocation HEALTH_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_illness");
    private static final ResourceLocation SPEED_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_fatigue_speed");
    private static final ResourceLocation STRENGTH_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_fatigue_strength");
    private static final double MAX_HEALTH_SHARE = 0.7D;
    private static final double PLAYER_HEALTH = 20.0D;
    private static final long COLLAPSE_TICKS = 70L;
    private static final DustParticleOptions BLOOD =
            new DustParticleOptions(new Vector3f(0.55F, 0.05F, 0.06F), 0.7F);

    private MobSymptoms() {
    }

    public static void apply(Mob mob, MobRadiation data, long delta) {
        Physiology body = data.body;
        RandomSource random = mob.getRandom();
        double seconds = delta / 20.0D;
        double frequency = RadiationConfig.symptomFrequency() * Math.min(seconds, 30.0D);
        double scale = scale(mob);
        long now = mob.level().getGameTime();
        float floor = mob.getMaxHealth() * 0.1F;

        double bleeding = body.bleeding();
        if (bleeding > 0.35D && random.nextDouble() < bleeding * 0.006D * frequency) {
            bleed(mob, data, bleeding);
        }
        if (now < data.bleedUntil && mob.getHealth() > floor) {
            hurt(mob, 0.5D * Math.min(seconds, 2.0D) * scale);
        }

        if (body.vascular > 0.2D && random.nextDouble() < body.vascular * 0.02D * frequency) {
            data.collapseUntil = now + COLLAPSE_TICKS;
            mob.getNavigation().stop();
        }

        double failure = body.failure;
        if (failure > 0.25D && mob.getHealth() > floor
                && random.nextDouble() < (failure - 0.2D) * 0.08D * frequency) {
            hurt(mob, (1.0D + 2.0D * failure) * scale);
        }

        int skin = body.skinLevel();
        if (skin >= 2 && mob.getHealth() > floor
                && random.nextDouble() < (skin == 2 ? 0.004D : 0.012D) * frequency) {
            hurt(mob, scale);
        }

        attributes(mob, data, now);
    }

    private static double scale(Mob mob) {
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        double base = health == null ? PLAYER_HEALTH : health.getBaseValue();
        return Math.max(0.1D, base / PLAYER_HEALTH);
    }

    private static void hurt(Mob mob, double amount) {
        mob.hurt(RadiationRegistry.damage(mob.level()), (float) Math.max(0.25D, amount));
    }

    private static void bleed(Mob mob, MobRadiation data, double bleeding) {
        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(BLOOD, mob.getX(), mob.getEyeY() - 0.1D, mob.getZ(), 4,
                    mob.getBbWidth() * 0.2D, 0.05D, mob.getBbWidth() * 0.2D, 0.0D);
        }
        data.bleedUntil = mob.level().getGameTime() + (long) (40 + 80 * bleeding);
    }

    private static void attributes(Mob mob, MobRadiation data, long now) {
        Physiology body = data.body;
        double fatigue = body.fatigue();
        boolean down = now < data.collapseUntil;
        modifier(mob, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER, down ? -0.85D : -0.3D * fatigue);
        modifier(mob, Attributes.ATTACK_DAMAGE, STRENGTH_MODIFIER, -0.35D * fatigue);

        double loss = 9.0D * Math.min(1.0D, body.failure) + 4.0D * body.cytopenia()
                + (body.skinLevel() >= 3 ? 3.0D : 0.0D);
        double share = Mth.clamp(loss / PLAYER_HEALTH, 0.0D, MAX_HEALTH_SHARE);
        modifier(mob, Attributes.MAX_HEALTH, HEALTH_MODIFIER, -share);
        if (mob.getHealth() > mob.getMaxHealth()) {
            mob.setHealth(mob.getMaxHealth());
        }
    }

    private static void modifier(Mob mob, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        double rounded = Math.round(amount * 100.0D) / 100.0D;
        if (Math.abs(rounded) < 0.01D) {
            instance.removeModifier(id);
            return;
        }
        AttributeModifier current = instance.getModifier(id);
        if (current == null || current.amount() != rounded) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, rounded,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    public static void clearModifiers(Mob mob) {
        remove(mob, Attributes.MAX_HEALTH, HEALTH_MODIFIER);
        remove(mob, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER);
        remove(mob, Attributes.ATTACK_DAMAGE, STRENGTH_MODIFIER);
    }

    private static void remove(Mob mob, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }

    public static void die(Mob mob) {
        clearModifiers(mob);
        mob.hurt(RadiationRegistry.damage(mob.level()), Float.MAX_VALUE);
    }
}
