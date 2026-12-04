package net.multyfora.sta.compat.simulated;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

import net.createmod.catnip.render.SpriteShiftEntry;
import net.createmod.catnip.render.SpriteShifter;
import net.multyfora.sta.SplittheAtom;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@OnlyIn(Dist.CLIENT)
public final class SteelCableClient {

    public static final Look BARE = look("", "bare");
    public static final Look INSULATED = look("insulated_", "insulated");

    public record Look(PartialModel rope, PartialModel knot, PartialModel connectorKnot, PartialModel socket,
            PartialModel coil, SpriteShiftEntry coilShift) {
    }

    private SteelCableClient() {
    }

    public static void init() {
    }

    public static Look of(int kind) {
        return kind == SteelCableLinks.INSULATED ? INSULATED : BARE;
    }

    private static Look look(String model, String texture) {
        return new Look(partial(model + "rope"), partial(model + "knot"), partial(model + "connector_knot"),
                partial(model + "socket"), partial(model + "coil"),
                SpriteShifter.get(texture(texture + "_coil"), texture(texture + "_coil_scroll")));
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SplittheAtom.CABLE_CONNECTOR_ENTITY.get(), SteelCableConnectorRenderer::new);
    }

    private static PartialModel partial(String name) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/steel_cable/" + name));
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/steel_cable/" + name);
    }
}
