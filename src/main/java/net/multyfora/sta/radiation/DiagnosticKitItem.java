package net.multyfora.sta.radiation;

import net.multyfora.sta.StaSounds;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

public class DiagnosticKitItem extends Item {

    private static final int USE_TICKS = 40;
    private static final DustParticleOptions BLOOD =
            new DustParticleOptions(new Vector3f(0.62F, 0.09F, 0.09F), 0.5F);

    public DiagnosticKitItem(Properties properties) {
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
        if (!(entity instanceof ServerPlayer player) || remaining >= USE_TICKS
                || remaining % 10 != 0) {
            return;
        }
        Vec3 look = player.getLookAngle();
        ((ServerLevel) level).sendParticles(BLOOD, player.getX() + look.x * 0.6D, player.getEyeY() - 0.55D,
                player.getZ() + look.z * 0.6D, 1, 0.05D, 0.02D, 0.05D, 0.0D);
        if (remaining == USE_TICKS - 10) {
            level.playSound(null, player.blockPosition(), StaSounds.MEDICAL_INJECT.get(), SoundSource.PLAYERS,
                    0.35F, 1.3F);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer server) {
            PlayerRadiation data = RadiationRegistry.data(server);
            RadiationNetwork.report(server, data);
            server.playNotifySound(StaSounds.KIT_READOUT.get(), SoundSource.PLAYERS, 0.6F, 1.0F);
            if (!server.getAbilities().instabuild) {
                stack.shrink(1);
            }
            server.getCooldowns().addCooldown(stack.getItem(), 100);
        }
        return stack;
    }
}
