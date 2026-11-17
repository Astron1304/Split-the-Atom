package net.multyfora.sta.compat.simulated.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.simulated_team.simulated.content.blocks.rope.rope_connector.RopeConnectorBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.rope_connector.RopeConnectorRenderer;

import net.multyfora.sta.compat.simulated.SteelCableClient;
import net.multyfora.sta.compat.simulated.SteelCableLinks;

@Mixin(value = RopeConnectorRenderer.class, remap = false)
public abstract class RopeConnectorRendererMixin {

    @ModifyExpressionValue(method = "renderSafe", at = @At(value = "FIELD",
            target = "Ldev/simulated_team/simulated/index/SimPartialModels;ROPE_CONNECTOR_KNOT:Ldev/engine_room/flywheel/lib/model/baked/PartialModel;"))
    private PartialModel sta$steelClamp(PartialModel model, RopeConnectorBlockEntity be) {
        int kind = SteelCableLinks.kind(be.getRopeHolder());
        return kind != SteelCableLinks.NONE ? SteelCableClient.of(kind).connectorKnot() : model;
    }
}
