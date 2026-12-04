package net.multyfora.sta.instrument;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@OnlyIn(Dist.CLIENT)
public final class InstrumentClient {

    private InstrumentClient() {
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Instruments.INSTRUMENT_ENTITY.get(), InstrumentRenderer::new);
        event.registerBlockEntityRenderer(Instruments.SYSTEM_LINK_ENTITY.get(), SystemLinkRenderer::new);
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(InstrumentRenderer.NEEDLE.modelLocation()));
    }
}
