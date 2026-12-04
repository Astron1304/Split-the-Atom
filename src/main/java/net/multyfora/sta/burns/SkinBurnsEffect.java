package net.multyfora.sta.burns;

import java.util.Set;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import net.neoforged.neoforge.common.EffectCure;

public class SkinBurnsEffect extends MobEffect {

    public SkinBurnsEffect() {
        super(MobEffectCategory.HARMFUL, 0xE0623A);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level() instanceof ServerLevel level && entity.tickCount % BurnTuning.interval(amplifier) == 0) {
            entity.hurt(SteamBurns.damage(level), BurnTuning.DAMAGE);
        }
        return true;
    }

    @Override
    public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance effectInstance) {
    }
}
