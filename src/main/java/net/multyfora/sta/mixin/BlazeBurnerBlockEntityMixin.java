package net.multyfora.sta.mixin;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity.FuelType;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaAdvancements;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

@Mixin(value = BlazeBurnerBlockEntity.class, remap = false)
public abstract class BlazeBurnerBlockEntityMixin {

    @Unique
    private static final String STA_YELLOWCAKE = "StaYellowcake";

    @Unique
    private static final double STA_FEED_WITNESS_RADIUS = 8.0D;

    @Shadow
    protected FuelType activeFuel;

    @Shadow
    protected int remainingBurnTime;

    @Shadow
    public boolean isCreative;

    @Unique
    private boolean sta$yellowcake;

    @Inject(method = "tryUpdateFuel", at = @At("RETURN"))
    private void sta$trackYellowcake(ItemStack stack, boolean forceOverflow, boolean simulate,
            CallbackInfoReturnable<Boolean> cir) {
        if (!simulate && cir.getReturnValueZ()) {
            sta$yellowcake = stack.is(SplittheAtom.YELLOWCAKE.get());
            BlazeBurnerBlockEntity burner = (BlazeBurnerBlockEntity) (Object) this;
            if (sta$yellowcake && burner.getLevel() instanceof ServerLevel level) {
                StaAdvancements.awardNear(level, Vec3.atCenterOf(burner.getBlockPos()), STA_FEED_WITNESS_RADIUS,
                        StaAdvancements.BLAZE_FED);
            }
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void sta$burnOut(CallbackInfo ci) {
        BlazeBurnerBlockEntity burner = (BlazeBurnerBlockEntity) (Object) this;
        Level level = burner.getLevel();
        if (level == null || level.isClientSide || isCreative || !sta$yellowcake
                || activeFuel != FuelType.SPECIAL || remainingBurnTime > 1) {
            return;
        }
        BlockPos pos = burner.getBlockPos();
        level.playSound(null, pos, SoundEvents.BLAZE_DEATH, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.destroyBlock(pos, false);
        ci.cancel();
    }

    @Inject(method = "write", at = @At("HEAD"))
    private void sta$writeYellowcake(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket,
            CallbackInfo ci) {
        if (sta$yellowcake) {
            compound.putBoolean(STA_YELLOWCAKE, true);
        }
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void sta$readYellowcake(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket,
            CallbackInfo ci) {
        sta$yellowcake = compound.getBoolean(STA_YELLOWCAKE);
    }
}
