package net.multyfora.sta.radiation.client;

import net.multyfora.sta.StaClientConfig;
import net.multyfora.sta.StaSounds;
import net.multyfora.sta.compat.curios.CuriosGeiger;
import net.multyfora.sta.radiation.DeviceComponents;
import net.multyfora.sta.radiation.GeigerCounterItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class GeigerClient {

    private static final double[] LAYER_CPS = {40.0D, 200.0D, 1000.0D, 4000.0D};
    private static final double SPRING = 140.0D;
    private static final double DAMPING = 13.0D;
    private static final int SUBSTEPS = 4;
    private static final float FAINT = 0.6F;

    private static final Loop[] LOOPS = new Loop[LAYER_CPS.length];
    private static boolean active;
    private static boolean muffled;
    private static double cps;
    private static double measured;
    private static double measuredGray;
    private static double needle;
    private static double previousNeedle;
    private static double velocity;
    private static int alarmCooldown;
    private static float power;
    private static float previousPower;

    private GeigerClient() {
    }

    public static boolean active() {
        return active || power > 0.0F;
    }

    public static boolean hud() {
        return power > 0.0F;
    }

    public static double measuredGray() {
        return measuredGray;
    }

    public static float needle(float partial) {
        return (float) Mth.lerp(partial, previousNeedle, needle);
    }

    public static float power(float partial) {
        return Mth.lerp(partial, previousPower, power);
    }

    public static void tick(Minecraft mc) {
        Player player = mc.player;
        previousNeedle = needle;
        previousPower = power;
        boolean inHand = player != null && !GeigerCounterItem.scanningHand(player).isEmpty();
        boolean worn = player != null && !inHand && !CuriosGeiger.worn(player).isEmpty();
        boolean holding = !mc.isPaused() && (inHand || worn);
        if (!holding) {
            if (active) {
                stopLoops();
            }
            active = false;
            RadiationHud.tick(0);
            power = Math.max(0.0F, power - 0.1F);
            settle(0.0D);
            if (player != null && !mc.isPaused()) {
                others(mc, player);
            }
            return;
        }
        if (!active) {
            active = true;
            measured = 0.4D;
        }
        if (muffled != worn) {
            stopLoops();
            muffled = worn;
        }
        power = worn ? Math.max(0.0F, power - 0.1F) : Math.min(1.0F, power + 0.1F);
        RandomSource random = player.getRandom();
        double gray = ClientRadiation.status().ambient();
        cps = GeigerCounterItem.countRate(gray);
        int counts = poisson(random, cps / 20.0D);
        RadiationHud.tick(counts);
        double tau = Mth.clamp(6.0D / Math.sqrt(Math.max(measured, 0.4D)), 0.6D, 3.0D);
        double perSecond = counts * 20.0D;
        measured += (perSecond - measured) * (1.0D - Math.exp(-0.05D / tau));
        double real = measured / Math.max(1.0E-3D, 1.0D - measured * GeigerCounterItem.DEAD_TIME);
        measuredGray = Math.max(0.0D, (real - 0.4D) / GeigerCounterItem.CPS_PER_GRAY_HOUR);
        settle(GeigerCounterItem.needle(measuredGray));
        sound(mc, random, counts);
        alarm(mc);
    }

    private static void settle(double target) {
        double dt = 0.05D / SUBSTEPS;
        for (int i = 0; i < SUBSTEPS; i++) {
            double accel = SPRING * (target - needle) - DAMPING * velocity;
            velocity += accel * dt;
            needle += velocity * dt;
            if (needle < 0.0D) {
                needle = 0.0D;
                velocity = Math.abs(velocity) * 0.3D;
            } else if (needle > 1.02D) {
                needle = 1.02D;
                velocity = -Math.abs(velocity) * 0.3D;
            }
        }
    }

    private static void sound(Minecraft mc, RandomSource random, int counts) {
        float volume = StaClientConfig.geigerVolume() * (muffled ? FAINT : 1.0F);
        double log = Math.log10(Math.max(cps, 0.01D));
        double singles = 1.0D - Mth.clamp((log - 1.3D) / 0.3D, 0.0D, 1.0D);
        if (singles > 0.0D && counts > 0 && volume > 0.0F) {
            int played = Math.min(counts, 2);
            for (int i = 0; i < played; i++) {
                play(mc, (muffled ? StaSounds.GEIGER_CLICK_MUFFLED : StaSounds.GEIGER_CLICK).get(), (float) (0.55D * singles) * volume,
                        0.92F + random.nextFloat() * 0.16F);
            }
        }
        for (int i = 0; i < LAYER_CPS.length; i++) {
            double weight = layerWeight(log, i) * volume;
            if (weight > 0.01D && LOOPS[i] == null) {
                LOOPS[i] = new Loop(layerSound(i));
                mc.getSoundManager().play(LOOPS[i]);
            }
            if (LOOPS[i] != null) {
                LOOPS[i].target = (float) (weight * 0.6D);
                if (LOOPS[i].isStopped()) {
                    LOOPS[i] = null;
                }
            }
        }
    }

    private static double layerWeight(double log, int index) {
        double center = Math.log10(LAYER_CPS[index]);
        double below = index == 0 ? center - 0.3D : Math.log10(LAYER_CPS[index - 1]);
        double above = index == LAYER_CPS.length - 1 ? Double.MAX_VALUE : Math.log10(LAYER_CPS[index + 1]);
        if (log <= below || log >= above) {
            return 0.0D;
        }
        if (log <= center) {
            return (log - below) / (center - below);
        }
        return above == Double.MAX_VALUE ? 1.0D : (above - log) / (above - center);
    }

    private static SoundEvent layerSound(int index) {
        if (muffled) {
            return switch (index) {
                case 0 -> StaSounds.GEIGER_CRACKLE_LOW_MUFFLED.get();
                case 1 -> StaSounds.GEIGER_CRACKLE_MID_MUFFLED.get();
                case 2 -> StaSounds.GEIGER_CRACKLE_HIGH_MUFFLED.get();
                default -> StaSounds.GEIGER_CRACKLE_ROAR_MUFFLED.get();
            };
        }
        return switch (index) {
            case 0 -> StaSounds.GEIGER_CRACKLE_LOW.get();
            case 1 -> StaSounds.GEIGER_CRACKLE_MID.get();
            case 2 -> StaSounds.GEIGER_CRACKLE_HIGH.get();
            default -> StaSounds.GEIGER_CRACKLE_ROAR.get();
        };
    }

    private static void alarm(Minecraft mc) {
        if (alarmCooldown > 0) {
            alarmCooldown--;
            return;
        }
        if (measuredGray < GeigerCounterItem.DANGER) {
            return;
        }
        alarmCooldown = measuredGray >= 1.0D ? 6 : measuredGray >= 0.1D ? 12 : 30;
        play(mc, (muffled ? StaSounds.GEIGER_ALARM_MUFFLED : StaSounds.GEIGER_ALARM).get(),
                0.45F * StaClientConfig.geigerVolume() * (muffled ? FAINT : 1.0F),
                measuredGray >= 0.1D ? 1.12F : 1.0F);
    }

    private static void others(Minecraft mc, Player self) {
        if (mc.level == null || StaClientConfig.geigerVolume() <= 0.0F) {
            return;
        }
        RandomSource random = self.getRandom();
        for (Player other : mc.level.players()) {
            if (other == self || other.distanceToSqr(self) > 256.0D) {
                continue;
            }
            ItemStack device = GeigerCounterItem.scanningHand(other);
            boolean pocket = device.isEmpty();
            if (pocket) {
                device = CuriosGeiger.worn(other);
            }
            if (device.isEmpty()) {
                continue;
            }
            double position = DeviceComponents.geigerLevel(device);
            if (position <= 0.0D) {
                continue;
            }
            double gray = GeigerCounterItem.BACKGROUND
                    * Math.pow(GeigerCounterItem.FULL_SCALE / GeigerCounterItem.BACKGROUND, position);
            int counts = Math.min(2, poisson(random, GeigerCounterItem.countRate(gray) / 20.0D));
            for (int i = 0; i < counts; i++) {
                mc.level.playLocalSound(other.getX(), other.getEyeY() - 0.4D, other.getZ(),
                        (pocket ? StaSounds.GEIGER_CLICK_MUFFLED : StaSounds.GEIGER_CLICK).get(), SoundSource.PLAYERS,
                        0.35F * StaClientConfig.geigerVolume() * (pocket ? FAINT : 1.0F),
                        0.92F + random.nextFloat() * 0.16F, false);
            }
        }
    }

    private static void play(Minecraft mc, SoundEvent event, float volume, float pitch) {
        if (volume <= 0.0F) {
            return;
        }
        mc.getSoundManager().play(new SimpleSoundInstance(event.getLocation(), SoundSource.PLAYERS, volume, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D,
                true));
    }

    private static void stopLoops() {
        for (int i = 0; i < LOOPS.length; i++) {
            if (LOOPS[i] != null) {
                LOOPS[i].target = 0.0F;
                LOOPS[i] = null;
            }
        }
    }

    public static int poisson(RandomSource random, double lambda) {
        if (lambda <= 0.0D) {
            return 0;
        }
        if (lambda > 30.0D) {
            return Math.max(0, (int) Math.round(lambda + random.nextGaussian() * Math.sqrt(lambda)));
        }
        double limit = Math.exp(-lambda);
        double product = random.nextDouble();
        int k = 0;
        while (product > limit) {
            product *= random.nextDouble();
            k++;
        }
        return k;
    }

    private static final class Loop extends AbstractTickableSoundInstance {

        private float target;

        Loop(SoundEvent event) {
            super(event, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0.0001F;
        }

        @Override
        public void tick() {
            volume += (target - volume) * 0.35F;
            if (target <= 0.0F && volume < 0.01F) {
                stop();
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}
