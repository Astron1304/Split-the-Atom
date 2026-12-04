package net.multyfora.sta.radiation;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.multyfora.sta.StaSounds;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public class DosimeterItem extends Item {

    public static final double[] ALARMS = {0.05D, 0.5D, 2.0D};
    public static final int RESET_TICKS = 25;
    private static final Map<UUID, Integer> ALARM_TIER = new ConcurrentHashMap<>();

    public DosimeterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof ServerPlayer server)) {
            return;
        }
        int used = getUseDuration(stack, entity) - remaining;
        if (used == 4) {
            server.playNotifySound(StaSounds.DOSIMETER_BEEP.get(), SoundSource.PLAYERS, 0.4F, 1.0F);
        }
        if (server.isShiftKeyDown() && used == RESET_TICKS) {
            PlayerRadiation data = RadiationRegistry.data(server);
            DeviceComponents.setDosimeterDose(stack, 0.0D);
            DeviceComponents.setDosimeterBaseline(stack, data.lifetime);
            ALARM_TIER.remove(server.getUUID());
            server.displayClientMessage(Component.translatable("message.sta.radiation.dosimeter.reset"), true);
            server.playNotifySound(StaSounds.DOSIMETER_BEEP.get(), SoundSource.PLAYERS, 0.5F, 1.35F);
            server.playNotifySound(StaSounds.DOSIMETER_BEEP.get(), SoundSource.PLAYERS, 0.5F, 1.6F);
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    public static void record(ServerPlayer player, PlayerRadiation data) {
        for (ItemStack stack : player.getInventory().items) {
            record(stack, player, data);
        }
        for (ItemStack stack : player.getInventory().offhand) {
            record(stack, player, data);
        }
        for (ItemStack stack : player.getInventory().armor) {
            record(stack, player, data);
        }
    }

    private static void record(ItemStack stack, ServerPlayer player, PlayerRadiation data) {
        if (!(stack.getItem() instanceof DosimeterItem)) {
            return;
        }
        double baseline = DeviceComponents.dosimeterBaseline(stack);
        double dose = DeviceComponents.dosimeterDose(stack) + Math.max(0.0D, data.lifetime - baseline);
        DeviceComponents.setDosimeterBaseline(stack, data.lifetime);
        DeviceComponents.setDosimeterDose(stack, dose);
        alarm(player, dose);
    }

    public static int tier(double dose) {
        int tier = 0;
        for (double alarm : ALARMS) {
            if (dose >= alarm) {
                tier++;
            } else {
                break;
            }
        }
        return tier;
    }

    public static float levelFor(double dose) {
        return switch (tier(dose)) {
            case 1 -> 0.30F;
            case 2 -> 0.55F;
            case 3 -> 0.85F;
            default -> 0.15F;
        };
    }

    private static void alarm(ServerPlayer player, double dose) {
        int tier = tier(dose);
        int previous = ALARM_TIER.getOrDefault(player.getUUID(), 0);
        if (tier <= previous) {
            return;
        }
        ALARM_TIER.put(player.getUUID(), tier);
        player.playNotifySound(StaSounds.DOSIMETER_ALARM.get(), SoundSource.PLAYERS, 0.6F, 0.9F + 0.1F * tier);
        player.displayClientMessage(
                Component.translatable("message.sta.radiation.dosimeter.alarm." + tier), true);
    }

    public static void forget(UUID id) {
        ALARM_TIER.remove(id);
    }
}
