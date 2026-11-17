package net.multyfora.sta.compat.simulated.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.RopeStrandRenderer;

import net.multyfora.sta.compat.simulated.SteelCableClient;
import net.multyfora.sta.compat.simulated.SteelCableLinks;

@Mixin(value = RopeStrandRenderer.class, remap = false)
public abstract class RopeStrandRendererMixin {

    @ModifyExpressionValue(method = "render", at = @At(value = "FIELD",
            target = "Ldev/simulated_team/simulated/index/SimPartialModels;ROPE:Ldev/engine_room/flywheel/lib/model/baked/PartialModel;"))
    private static PartialModel sta$steelSegment(PartialModel model, SmartBlockEntity be,
            RopeStrandHolderBehavior ropeHolder) {
        return SteelCableLinks.isSteel(ropeHolder) ? SteelCableClient.of(SteelCableLinks.kind(ropeHolder)).rope() : model;
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "FIELD",
            target = "Ldev/simulated_team/simulated/index/SimPartialModels;ROPE_KNOT:Ldev/engine_room/flywheel/lib/model/baked/PartialModel;"))
    private static PartialModel sta$steelKnot(PartialModel model, SmartBlockEntity be,
            RopeStrandHolderBehavior ropeHolder) {
        return SteelCableLinks.isSteel(ropeHolder) ? SteelCableClient.of(SteelCableLinks.kind(ropeHolder)).knot() : model;
    }
}
