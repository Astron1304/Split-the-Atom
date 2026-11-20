package net.multyfora.sta.radiation;

import net.multyfora.sta.StaAdvancements;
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

public class TreatmentItem extends Item {

    public enum Kind {
        IODINE("iodine", 1.0D, 32, UseAnim.NONE, 30),
        CHELATOR("chelator", 3.0D, 32, UseAnim.NONE, 40),
        ANTIEMETIC("antiemetic", 0.5D, 32, UseAnim.NONE, 30),
        STIMULANT("stimulant", 5.0D, 26, UseAnim.NONE, 60),
        ANTIBIOTIC("antibiotic", 3.0D, 32, UseAnim.NONE, 30);

        private final String key;
        private final double days;
        private final int useTicks;
        private final UseAnim anim;
        private final int cooldown;

        Kind(String key, double days, int useTicks, UseAnim anim, int cooldown) {
            this.key = key;
            this.days = days;
            this.useTicks = useTicks;
            this.anim = anim;
            this.cooldown = cooldown;
        }

        public String key() {
            return key;
        }

        public double days() {
            return days;
        }

        public int useTicks() {
            return useTicks;
        }

        public UseAnim anim() {
            return anim;
        }

        public int cooldown() {
            return cooldown;
        }
    }

    private static final double STACK_LIMIT = 2.0D;
    private final Kind kind;

    public TreatmentItem(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return kind.useTicks();
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return kind.anim();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            PlayerRadiation data = RadiationRegistry.data(player);
            apply(data, kind);
            if (kind == Kind.CHELATOR) {
                StaAdvancements.award(player, StaAdvancements.BLUE_PILL);
            }
            player.displayClientMessage(
                    Component.translatable("message.sta.radiation.treated." + kind.key()), true);
            sound(player);
            player.getCooldowns().addCooldown(stack.getItem(), kind.cooldown());
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }

    private void sound(ServerPlayer player) {
        if (kind != Kind.STIMULANT) {
            player.level().playSound(null, player.blockPosition(), StaSounds.MEDICAL_SWALLOW.get(),
                    SoundSource.PLAYERS, 0.45F, 0.95F + player.getRandom().nextFloat() * 0.1F);
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (level.isClientSide) {
            return;
        }
        int used = kind.useTicks() - remaining;
        if (kind == Kind.STIMULANT) {
            if (used == Math.round(kind.useTicks() * 0.55F)) {
                level.playSound(null, entity.blockPosition(), StaSounds.MEDICAL_INJECT.get(), SoundSource.PLAYERS,
                        0.7F, 1.0F);
            }
        } else if (used == 1) {
            level.playSound(null, entity.blockPosition(), StaSounds.MEDICAL_PILLS.get(), SoundSource.PLAYERS, 0.45F,
                    1.0F);
        } else if (used == 12 || used == 17 || used == 21) {
            level.playSound(null, entity.blockPosition(), StaSounds.MEDICAL_PILLS.get(), SoundSource.PLAYERS, 0.22F,
                    1.25F + entity.getRandom().nextFloat() * 0.15F);
        }
    }

    public static void apply(PlayerRadiation data, Kind kind) {
        double bioDay = RadiationConfig.bioDayTicks();
        double ticks = kind.days() * bioDay;
        switch (kind) {
            case IODINE -> data.iodine = Math.max(data.iodine, ticks);
            case CHELATOR -> data.chelation = Math.min(data.chelation + ticks, STACK_LIMIT * ticks);
            case ANTIEMETIC -> data.antiemetic = Math.min(data.antiemetic + ticks, STACK_LIMIT * ticks);
            case STIMULANT -> {
                if (data.support <= 0.0D) {
                    data.supportWarm = 0.0D;
                }
                data.support = Math.min(data.support + ticks, STACK_LIMIT * ticks);
            }
            case ANTIBIOTIC -> data.antibiotic = Math.min(data.antibiotic + ticks, STACK_LIMIT * ticks);
        }
    }
}
