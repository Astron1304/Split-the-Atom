package net.multyfora.sta.radiation;

import net.multyfora.sta.StaAdvancements;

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

        private static final double WET = 0.03D;
    private static final double DRY = 0.5D;

    public DeconSoapItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return MedicalMotion.SOAP.ticks();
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
        boolean wet = entity.isInWaterOrRain();
        MedicalMotion.SOAP.play(level, entity, remaining, wet ? 1.0F : 0.7F);
        if (!(level instanceof ServerLevel server) || remaining % 5 != 0) {
            return;
        }
        Vec3 look = entity.getLookAngle();
        double x = entity.getX() + look.x * 0.35D;
        double y = entity.getEyeY() - 0.75D;
        double z = entity.getZ() + look.z * 0.35D;
        for (ServerPlayer viewer : server.players()) {
            if (viewer != entity) {
                server.sendParticles(viewer, wet ? ParticleTypes.BUBBLE_POP : ParticleTypes.WHITE_ASH, false, x, y, z,
                        wet ? 3 : 2, 0.12D, 0.08D, 0.12D, 0.0D);
            }
        }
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
