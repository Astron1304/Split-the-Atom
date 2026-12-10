package net.multyfora.sta.radiation;

import net.multyfora.sta.StaSounds;
import net.multyfora.sta.compat.curios.CuriosGeiger;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class GeigerCounterItem extends Item {

    public static final double BACKGROUND = 1.5E-7D;
    public static final double FULL_SCALE = 10.0D;
    public static final double DANGER = 1.0E-3D;
    public static final double CPS_PER_GRAY_HOUR = 3.5E5D;
    public static final double DEAD_TIME = 1.0E-4D;

    public GeigerCounterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            boolean scanning = DeviceComponents.geigerScanning(stack);
            DeviceComponents.setGeigerScanning(stack, !scanning);
            if (!scanning) {
                PlayerRadiation data = RadiationRegistry.data(server);
                RadiationProcessor.sample(server, data);
                DeviceComponents.setGeigerLevel(stack, needle(data.ambientRate));
                RadiationNetwork.status(server, data, RadiationProcessor.exempt(server));
            }
            server.level().playSound(null, server.blockPosition(), StaSounds.GEIGER_SWITCH.get(),
                    SoundSource.PLAYERS, 0.5F, scanning ? 0.85F : 1.0F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    public static boolean holding(Player player) {
        return !device(player).isEmpty();
    }

    public static ItemStack device(Player player) {
        ItemStack hand = scanningHand(player);
        return hand.isEmpty() ? CuriosGeiger.worn(player) : hand;
    }

    public static ItemStack scanningHand(Player player) {
        if (DeviceComponents.geigerScanning(player.getMainHandItem())) {
            return player.getMainHandItem();
        }
        if (DeviceComponents.geigerScanning(player.getOffhandItem())) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }

    public static void update(ServerPlayer player, PlayerRadiation data) {
        ItemStack device = device(player);
        if (!device.isEmpty()) {
            DeviceComponents.setGeigerLevel(device, Math.round(needle(data.ambientRate) * 16.0F) / 16.0F);
        }
    }

    public static double countRate(double grayPerHour) {
        if (grayPerHour <= 0.0D) {
            return 0.0D;
        }
        double real = 0.4D + Math.max(0.0D, grayPerHour) * CPS_PER_GRAY_HOUR;
        return real / (1.0D + real * DEAD_TIME);
    }

    public static float needle(double grayPerHour) {
        double rate = Math.max(grayPerHour, BACKGROUND);
        double position = Math.log10(rate / BACKGROUND) / Math.log10(FULL_SCALE / BACKGROUND);
        return Mth.clamp((float) position, 0.0F, 1.0F);
    }

    public static int tier(double grayPerHour) {
        if (grayPerHour >= 1.0D) {
            return 4;
        }
        if (grayPerHour >= DANGER) {
            return 3;
        }
        if (grayPerHour >= 2.0E-5D) {
            return 2;
        }
        if (grayPerHour >= 1.0E-6D) {
            return 1;
        }
        return 0;
    }
}
