package net.multyfora.sta.compat.simulated.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchRenderer;

import net.createmod.catnip.render.SpriteShiftEntry;
import net.multyfora.sta.compat.simulated.SteelCableClient;
import net.multyfora.sta.compat.simulated.SteelCableLinks;

@Mixin(value = RopeWinchRenderer.class, remap = false)
public abstract class RopeWinchRendererMixin {

    @ModifyExpressionValue(method = "renderComponents", at = @At(value = "FIELD",
            target = "Ldev/simulated_team/simulated/index/SimPartialModels;ROPE_WINCH_ROPE_COIL:Ldev/engine_room/flywheel/lib/model/baked/PartialModel;"))
    private PartialModel sta$steelCoil(PartialModel model, RopeWinchBlockEntity be) {
        int kind = SteelCableLinks.kind(be.getRopeHolder());
        return kind != SteelCableLinks.NONE ? SteelCableClient.of(kind).coil() : model;
    }

    @ModifyExpressionValue(method = "renderComponents", at = @At(value = "INVOKE",
            target = "Ldev/simulated_team/simulated/content/blocks/rope/rope_winch/RopeWinchRenderer;getCoilShift()Lnet/createmod/catnip/render/SpriteShiftEntry;"))
    private SpriteShiftEntry sta$steelCoilShift(SpriteShiftEntry shift, RopeWinchBlockEntity be) {
        int kind = SteelCableLinks.kind(be.getRopeHolder());
        return kind != SteelCableLinks.NONE ? SteelCableClient.of(kind).coilShift() : shift;
    }
}
