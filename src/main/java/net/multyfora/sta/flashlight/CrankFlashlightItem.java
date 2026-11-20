package net.multyfora.sta.flashlight;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public class CrankFlashlightItem extends Item {

    public static final int MAX_CHARGE = 3 * 60 * 20;
    public static final int CRANK_CHARGE = 6 * 20;
    public static final int FULL_BRIGHTNESS_CHARGE = 5 * CRANK_CHARGE;
    public static final int CRANK_TICKS = 6;
    private static final int DRAIN_TICKS = 20;
    private static final int USE_DURATION = 72000;
    private static final Map<UUID, Long> LAST_CRANK = new HashMap<>();

    public CrankFlashlightItem(Properties properties) {
        super(properties);
    }

    public static int charge(ItemStack stack) {
        return stack.getOrDefault(FlashlightRegistry.CHARGE.get(), 0);
    }

    public static void setCharge(ItemStack stack, int charge) {
        if (charge > 0) {
            stack.set(FlashlightRegistry.CHARGE.get(), Math.min(charge, MAX_CHARGE));
        } else {
            stack.remove(FlashlightRegistry.CHARGE.get());
        }
    }

    public static int brightness(int charge) {
        if (charge <= 0) {
            return 0;
        }
        return Math.min(15, 1 + Mth.ceil(14.0F * charge / FULL_BRIGHTNESS_CHARGE));
    }

    public static int brightness(ItemStack stack) {
        return stack.getItem() instanceof CrankFlashlightItem ? brightness(charge(stack)) : 0;
    }

    public static boolean cranking(Player player) {
        return player.isUsingItem() && player.getUseItem().getItem() instanceof CrankFlashlightItem;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide) {
            return;
        }
        long now = level.getGameTime();
        Long last = LAST_CRANK.get(entity.getUUID());
        if (last != null && now - last < CRANK_TICKS && now >= last) {
            return;
        }
        LAST_CRANK.put(entity.getUUID(), now);
        setCharge(stack, Math.min(MAX_CHARGE, charge(stack) + CRANK_CHARGE));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        boolean mainHand = player.getMainHandItem() == stack;
        if (!mainHand && player.getOffhandItem() != stack) {
            return;
        }
        int charge = charge(stack);
        if (charge <= 0 || cranking(player)) {
            return;
        }
        if (level.getGameTime() % DRAIN_TICKS == 0) {
            charge = Math.max(0, charge - DRAIN_TICKS);
            setCharge(stack, charge);
        }
        if (charge > 0 && (mainHand || brightness(player.getMainHandItem()) == 0)) {
            FlashlightBeams.shine(player, brightness(charge));
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return charge(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * charge(stack) / MAX_CHARGE);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFFD45A;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int seconds = Mth.ceil(charge(stack) / 20.0F);
        if (seconds > 0) {
            tooltip.add(Component.translatable("item.sta.crank_flashlight.charge",
                    String.format("%d:%02d", seconds / 60, seconds % 60)).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return oldStack.getItem() != newStack.getItem();
    }
}
