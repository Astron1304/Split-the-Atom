package net.multyfora.sta.mixin;

import java.util.Optional;

import com.simibubi.create.content.decoration.bracket.BracketBlock;
import com.simibubi.create.content.decoration.bracket.BracketBlock.BracketType;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.multyfora.sta.cable.CableBlock;
import net.multyfora.sta.cable.CableShape;
import net.multyfora.sta.reactor.ReactorHeatPipeBlock;

import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(value = BracketBlock.class, remap = false)
public abstract class BracketBlockMixin {

    @Shadow
    private Optional<BlockState> getSuitableBracket(Axis targetBlockAxis, Direction direction, BracketType type) {
        throw new AssertionError();
    }

    @Inject(method = "getSuitableBracket(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Ljava/util/Optional;",
            at = @At("HEAD"), cancellable = true)
    private void sta$cableBracket(BlockState state, Direction direction,
            CallbackInfoReturnable<Optional<BlockState>> cir) {
        if (state.getBlock() instanceof CableBlock) {
            Axis axis = null;
            if (CableShape.straight(state)) {
                for (Direction side : Direction.values()) {
                    if (CableShape.connected(state, side)) {
                        axis = side.getAxis();
                    }
                }
            }
            cir.setReturnValue(getSuitableBracket(axis, direction, BracketType.PIPE));
        }
        if (state.getBlock() instanceof ReactorHeatPipeBlock) {
            cir.setReturnValue(getSuitableBracket(ReactorHeatPipeBlock.straightAxis(state), direction,
                    BracketType.PIPE));
        }
    }
}
