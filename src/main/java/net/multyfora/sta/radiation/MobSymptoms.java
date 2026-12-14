package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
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
    private static final double PLAYER_HEALTH = 20.0D;
    private static final float HEALTH_FLOOR = 0.25F;
    private static final DustParticleOptions BLOOD =
            new DustParticleOptions(new Vector3f(0.55F, 0.05F, 0.06F), 0.7F);

    private MobSymptoms() {
    }

    public static void apply(Mob mob, MobRadiation data) {
        double dose = data.dose;
        if (dose >= MobRadiationProcessor.LETHAL_DOSE) {
            die(mob);
            return;
        }
        double sickness = Mth.clamp((dose - MobRadiationProcessor.SICK_DOSE)
                / (MobRadiationProcessor.LETHAL_DOSE - MobRadiationProcessor.SICK_DOSE), 0.0D, 1.0D);
        double severe = Mth.clamp((dose - MobRadiationProcessor.SEVERE_DOSE)
                / (MobRadiationProcessor.LETHAL_DOSE - MobRadiationProcessor.SEVERE_DOSE), 0.0D, 1.0D);
        modifier(mob, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER, -0.5D * sickness);
        modifier(mob, Attributes.ATTACK_DAMAGE, STRENGTH_MODIFIER, -0.5D * sickness);
        modifier(mob, Attributes.MAX_HEALTH, HEALTH_MODIFIER, -0.5D * severe);
        if (mob.getHealth() > mob.getMaxHealth()) {
            mob.setHealth(mob.getMaxHealth());
        }
        if (dose >= MobRadiationProcessor.SEVERE_DOSE && mob.getRandom().nextDouble() < 0.2D + 0.6D * severe) {
            if (mob.level() instanceof ServerLevel level) {
                level.sendParticles(BLOOD, mob.getX(), mob.getEyeY() - 0.1D, mob.getZ(), 4,
                        mob.getBbWidth() * 0.2D, 0.05D, mob.getBbWidth() * 0.2D, 0.0D);
            }
            if (mob.getHealth() > mob.getMaxHealth() * HEALTH_FLOOR) {
                mob.hurt(RadiationRegistry.damage(mob.level()), (float) (scale(mob) * (1.0D + 2.0D * severe)));
            }
        }
    }

    private static double scale(Mob mob) {
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        double base = health == null ? PLAYER_HEALTH : health.getBaseValue();
        return Math.max(0.25D, base / PLAYER_HEALTH);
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
