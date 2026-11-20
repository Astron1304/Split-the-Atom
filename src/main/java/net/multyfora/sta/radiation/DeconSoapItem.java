package net.multyfora.sta.radiation;

import net.multyfora.sta.StaAdvancements;
import net.multyfora.sta.StaSounds;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class DeconSoapItem extends Item {

    private static final int USE_TICKS = 60;
    private static final double WET = 0.03D;
    private static final double DRY = 0.5D;

    public DeconSoapItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (remaining % 11 != 0 || !(entity instanceof ServerPlayer player)) {
            return;
        }
        boolean wet = player.isInWaterOrRain();
        level.playSound(null, player.blockPosition(), StaSounds.MEDICAL_SCRUB.get(), SoundSource.PLAYERS,
                wet ? 0.45F : 0.35F, wet ? 1.1F : 0.9F + player.getRandom().nextFloat() * 0.15F);
        Vec3 look = player.getLookAngle();
        ((ServerLevel) level).sendParticles(wet ? ParticleTypes.BUBBLE_POP : ParticleTypes.WHITE_SMOKE,
                player.getX() + look.x * 0.4D, player.getEyeY() - 0.6D, player.getZ() + look.z * 0.4D, 3, 0.2D,
                0.15D, 0.2D, 0.0D);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            boolean wet = player.isInWaterOrRain();
            double remaining = wet ? WET : DRY;
            wash(player, RadiationRegistry.data(player), remaining);
            scrubHeld(player, remaining);
            StaAdvancements.award(player, StaAdvancements.WASHED);
            player.displayClientMessage(Component.translatable(wet ? "message.sta.radiation.washed"
                    : "message.sta.radiation.wiped"), true);
            if (wet) {
                player.playNotifySound(SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.35F, 1.0F);
            }
            if (!player.getAbilities().instabuild) {
                stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
            }
        }
        return stack;
    }

    public static void wash(ServerPlayer player, PlayerRadiation data, double remaining) {
        data.external *= remaining;
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET}) {
            Contamination.scale(player.getItemBySlot(slot), remaining);
        }
    }

    public static void scrubHeld(ServerPlayer player, double remaining) {
        if (Contamination.has(player.getMainHandItem())) {
            Contamination.scale(player.getMainHandItem(), remaining);
        }
        if (Contamination.has(player.getOffhandItem())) {
            Contamination.scale(player.getOffhandItem(), remaining);
        }
    }
}
