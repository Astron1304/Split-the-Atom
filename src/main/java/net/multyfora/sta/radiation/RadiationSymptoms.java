package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaAdvancements;
import net.multyfora.sta.StaSounds;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

public final class RadiationSymptoms {

    private static final ResourceLocation HEALTH_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_illness");
    private static final ResourceLocation SPEED_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_fatigue_speed");
    private static final ResourceLocation STRENGTH_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_fatigue_strength");
    private static final ResourceLocation MINING_MODIFIER =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_fatigue_mining");
    private static final double MAX_HEALTH_LOSS = 14.0D;
    private static final DustParticleOptions BLOOD =
            new DustParticleOptions(new Vector3f(0.55F, 0.05F, 0.06F), 0.7F);
    private static final long COLLAPSE_TICKS = 70L;

    private RadiationSymptoms() {
    }

    public static double fatigue(PlayerRadiation data) {
        return Mth.clamp(data.body.fatigue() + 0.12D * data.cancerStage, 0.0D, 1.0D);
    }

    public static boolean collapsed(ServerPlayer player, PlayerRadiation data) {
        return player.level().getGameTime() < data.collapseUntil;
    }

    public static void apply(ServerPlayer player, PlayerRadiation data, long delta, Physiology.Phase previous) {
        Physiology body = data.body;
        RandomSource random = player.getRandom();
        double seconds = delta / 20.0D;
        double frequency = RadiationConfig.symptomFrequency() * Math.min(seconds, 30.0D);

        announce(player, data, previous);

        double nausea = data.nauseaFelt();
        if (nausea > 0.25D && random.nextDouble() < (nausea - 0.2D) * 0.03D * frequency) {
            vomit(player, nausea);
        }

        double gut = body.gutDistress();
        if (gut > 0.0D) {
            player.causeFoodExhaustion((float) (0.35D * gut * Math.min(seconds, 60.0D)));
            if (gut > 0.4D && random.nextDouble() < gut * 0.01D * frequency) {
                say(player, "dehydration");
                player.causeFoodExhaustion(6.0F);
            }
        }

        double bleeding = body.bleeding();
        if (bleeding > 0.35D && random.nextDouble() < bleeding * 0.006D * frequency) {
            nosebleed(player, data, bleeding);
        }
        if (bleeding > 0.0D && (data.flags & PlayerRadiation.FLAG_BLEEDING_TOLD) == 0 && bleeding > 0.3D) {
            data.flags |= PlayerRadiation.FLAG_BLEEDING_TOLD;
            say(player, "bruising");
        }
        long now = player.level().getGameTime();
        if (now < data.bleedUntil && player.getHealth() > 2.0F) {
            player.hurt(RadiationRegistry.damage(player.level()), (float) (0.5D * Math.min(seconds, 1.0D)));
        }

        double fever = body.fever();
        if (fever > 0.3D && (data.flags & PlayerRadiation.FLAG_FEVER_TOLD) == 0) {
            data.flags |= PlayerRadiation.FLAG_FEVER_TOLD;
            say(player, "infection");
        }
        if (fever < 0.05D) {
            data.flags &= ~PlayerRadiation.FLAG_FEVER_TOLD;
        }
        if (body.platelets > 0.5D) {
            data.flags &= ~PlayerRadiation.FLAG_BLEEDING_TOLD;
        }

        if (body.vascular > 0.2D && random.nextDouble() < body.vascular * 0.02D * frequency) {
            collapse(player, data);
        }

        double failure = body.failure;
        if (failure > 0.25D && player.getHealth() > 1.0F
                && random.nextDouble() < (failure - 0.2D) * 0.08D * frequency) {
            player.hurt(RadiationRegistry.damage(player.level()), (float) (1.0D + 2.0D * failure));
        }

        skin(player, data, random, frequency);
        cancer(player, data);
        attributes(player, data);
    }

    private static void announce(ServerPlayer player, PlayerRadiation data, Physiology.Phase previous) {
        Physiology.Phase phase = data.phase;
        if (phase == previous) {
            return;
        }
        String key = switch (phase) {
            case PRODROMAL -> "prodrome";
            case LATENT -> previous == Physiology.Phase.PRODROMAL ? "latent" : null;
            case MANIFEST -> previous == Physiology.Phase.CRITICAL ? null : "manifest";
            case CRITICAL -> "critical";
            case RECOVERY -> previous.ill() ? "recovering" : null;
            case HEALTHY -> previous == Physiology.Phase.RECOVERY ? "recovered" : null;
        };
        if (key != null) {
            say(player, key);
        }
        if (phase == Physiology.Phase.PRODROMAL) {
            StaAdvancements.award(player, StaAdvancements.SICK);
        } else if (phase == Physiology.Phase.HEALTHY && previous == Physiology.Phase.RECOVERY) {
            StaAdvancements.award(player, StaAdvancements.RECOVERED);
        }
    }

    private static void skin(ServerPlayer player, PlayerRadiation data, RandomSource random, double frequency) {
        int level = data.body.skinLevel();
        if (level >= 1 && (data.flags & PlayerRadiation.FLAG_SKIN_TOLD) == 0) {
            data.flags |= PlayerRadiation.FLAG_SKIN_TOLD;
            say(player, "erythema");
        }
        if (level >= 2 && (data.flags & PlayerRadiation.FLAG_SKIN_BLISTER_TOLD) == 0) {
            data.flags |= PlayerRadiation.FLAG_SKIN_BLISTER_TOLD;
            say(player, "blisters");
        }
        if (level >= 3 && (data.flags & PlayerRadiation.FLAG_SKIN_ULCER_TOLD) == 0) {
            data.flags |= PlayerRadiation.FLAG_SKIN_ULCER_TOLD;
            say(player, "ulceration");
        }
        if (level == 0) {
            data.flags &= ~(PlayerRadiation.FLAG_SKIN_TOLD | PlayerRadiation.FLAG_SKIN_BLISTER_TOLD
                    | PlayerRadiation.FLAG_SKIN_ULCER_TOLD);
        }
        if (level >= 2 && player.getHealth() > 2.0F
                && random.nextDouble() < (level == 2 ? 0.004D : 0.012D) * frequency) {
            player.hurt(RadiationRegistry.damage(player.level()), 1.0F);
        }
    }

    private static void cancer(ServerPlayer player, PlayerRadiation data) {
        if (data.cancerStage >= 1 && (data.flags & PlayerRadiation.FLAG_CANCER_TOLD) == 0) {
            data.flags |= PlayerRadiation.FLAG_CANCER_TOLD;
            say(player, "malignancy");
        }
    }

    private static void attributes(ServerPlayer player, PlayerRadiation data) {
        Physiology body = data.body;
        double fatigue = fatigue(data);
        boolean down = collapsed(player, data);
        modifier(player, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER, down ? -0.85D : -0.3D * fatigue,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.ATTACK_DAMAGE, STRENGTH_MODIFIER, -0.35D * fatigue,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modifier(player, Attributes.BLOCK_BREAK_SPEED, MINING_MODIFIER, -0.4D * fatigue,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        double loss = 9.0D * Math.min(1.0D, body.failure) + 4.0D * body.cytopenia() + 2.0D * data.cancerStage
                + (body.skinLevel() >= 3 ? 3.0D : 0.0D);
        loss = Mth.clamp(Math.round(loss), 0.0D, MAX_HEALTH_LOSS);
        modifier(player, Attributes.MAX_HEALTH, HEALTH_MODIFIER, -loss, AttributeModifier.Operation.ADD_VALUE);
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void modifier(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id,
            double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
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
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, rounded, operation));
        }
    }

    public static void clearModifiers(ServerPlayer player) {
        remove(player, Attributes.MAX_HEALTH, HEALTH_MODIFIER);
        remove(player, Attributes.MOVEMENT_SPEED, SPEED_MODIFIER);
        remove(player, Attributes.ATTACK_DAMAGE, STRENGTH_MODIFIER);
        remove(player, Attributes.BLOCK_BREAK_SPEED, MINING_MODIFIER);
    }

    private static void remove(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(id);
        }
    }

    private static void vomit(ServerPlayer player, double nausea) {
        int food = nausea > 0.7D ? 4 : nausea > 0.45D ? 3 : 2;
        player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - food));
        player.getFoodData().setSaturation(0.0F);
        player.level().playSound(null, player.blockPosition(), StaSounds.SICK_RETCH.get(), SoundSource.PLAYERS,
                0.7F, 0.9F + player.getRandom().nextFloat() * 0.2F);
        RadiationNetwork.event(player, RadiationNetwork.EVENT_VOMIT);
        say(player, "vomit");
    }

    private static void nosebleed(ServerPlayer player, PlayerRadiation data, double bleeding) {
        Vec3 look = player.getLookAngle();
        player.serverLevel().sendParticles(BLOOD, player.getX() + look.x * 0.3D, player.getEyeY() - 0.15D,
                player.getZ() + look.z * 0.3D, 4, 0.05D, 0.05D, 0.05D, 0.0D);
        data.bleedUntil = player.level().getGameTime() + (long) (40 + 80 * bleeding);
        RadiationNetwork.event(player, RadiationNetwork.EVENT_BLEED);
        say(player, "nosebleed");
    }

    private static void collapse(ServerPlayer player, PlayerRadiation data) {
        data.collapseUntil = player.level().getGameTime() + COLLAPSE_TICKS;
        RadiationNetwork.event(player, RadiationNetwork.EVENT_COLLAPSE);
        say(player, "faint");
    }

    public static void onDamaged(ServerPlayer player, PlayerRadiation data, float amount) {
        double bleeding = data.body.bleeding();
        if (bleeding > 0.2D && amount >= 2.0F) {
            data.bleedUntil = Math.max(data.bleedUntil,
                    player.level().getGameTime() + (long) (60 + 120 * bleeding));
        }
    }

    public static double healFactor(PlayerRadiation data) {
        return healFactor(data.body);
    }

    public static double healFactor(Physiology body) {
        return (1.0D - 0.8D * body.cytopenia()) * (1.0D - 0.5D * body.gutDistress()) * (1.0D - 0.7D * body.fever())
                * (1.0D - 0.9D * Math.min(1.0D, body.failure));
    }

    public static double damageFactor(PlayerRadiation data) {
        return damageFactor(data.body);
    }

    public static double damageFactor(Physiology body) {
        return 1.0D + 0.5D * body.bleeding();
    }

    private static void say(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.sta.radiation." + key), true);
    }

    public static void die(ServerPlayer player) {
        clearModifiers(player);
        player.hurt(RadiationRegistry.damage(player.level()), Float.MAX_VALUE);
    }
}
