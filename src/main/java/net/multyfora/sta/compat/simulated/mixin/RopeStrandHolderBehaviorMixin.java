package net.multyfora.sta.compat.simulated.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;

import net.multyfora.sta.compat.simulated.SteelCableHolder;
import net.multyfora.sta.compat.simulated.SteelCableItem;
import net.multyfora.sta.compat.simulated.SteelCableLinks;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

@Mixin(value = RopeStrandHolderBehavior.class, remap = false)
public abstract class RopeStrandHolderBehaviorMixin implements SteelCableHolder {

    @Unique
    private static final String STA$KEY = "sta:steel_cable";

    @Shadow
    public abstract boolean isAttached();

    @Unique
    private int sta$cable;

    @Override
    public int sta$cable() {
        return isAttached() ? sta$cable : SteelCableLinks.NONE;
    }

    @Override
    public void sta$setCable(int kind) {
        sta$cable = kind;
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void sta$writeSteel(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket,
            CallbackInfo ci) {
        int kind = sta$cable();
        if (kind != SteelCableLinks.NONE) {
            nbt.putByte(STA$KEY, (byte) kind);
        }
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void sta$readSteel(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket,
            CallbackInfo ci) {
        sta$cable = nbt.getByte(STA$KEY);
    }

    @Inject(method = "createRope", at = @At("RETURN"))
    private void sta$markCreated(RopeStrandHolderBehavior target, boolean dropItem,
            CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) {
            return;
        }
        int kind = SteelCableItem.placing();
        sta$setCable(kind);
        ((SteelCableHolder) target).sta$setCable(kind);
        if (kind != SteelCableLinks.NONE) {
            ((BlockEntityBehaviour) (Object) this).blockEntity.notifyUpdate();
            target.blockEntity.notifyUpdate();
        }
    }

    @ModifyVariable(method = "destroyRope", at = @At("STORE"))
    private ItemStack sta$dropSteelCable(ItemStack stack) {
        return sta$cable != SteelCableLinks.NONE ? SteelCableLinks.stack(sta$cable) : stack;
    }

    @ModifyArg(method = "destroyRope", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),
            index = 4)
    private SoundEvent sta$steelBreakSound(SoundEvent sound) {
        return sta$cable != SteelCableLinks.NONE ? SoundEvents.CHAIN_BREAK : sound;
    }

    @ModifyArg(method = "destroyRope", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"),
            index = 0)
    private ParticleOptions sta$steelBreakParticles(ParticleOptions particles) {
        if (sta$cable == SteelCableLinks.NONE) {
            return particles;
        }
        return new BlockParticleOption(ParticleTypes.BLOCK, sta$cable == SteelCableLinks.INSULATED
                ? Blocks.DRIED_KELP_BLOCK.defaultBlockState() : Blocks.CHAIN.defaultBlockState());
    }
}
