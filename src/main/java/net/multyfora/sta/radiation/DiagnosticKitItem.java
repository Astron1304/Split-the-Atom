package net.multyfora.sta.radiation;

import net.multyfora.sta.StaSounds;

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

public class DiagnosticKitItem extends Item {


    public DiagnosticKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return MedicalMotion.ANALYZER.ticks();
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
        MedicalMotion.ANALYZER.play(level, entity, remaining, 1.0F);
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
