package net.multyfora.sta.generator;

import net.multyfora.sta.SplittheAtom;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class GeneratorClient {

    private GeneratorClient() {
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> SimpleBlockEntityVisualizer.builder(SplittheAtom.ELECTRIC_GENERATOR_ENTITY.get())
                .factory(GeneratorVisual::new)
                .skipVanillaRender(be -> true)
                .apply());
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SplittheAtom.ELECTRIC_GENERATOR_ENTITY.get(), GeneratorRenderer::new);
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (PartialModel model : GeneratorPieces.OWN_MODELS) {
            event.register(ModelResourceLocation.standalone(model.modelLocation()));
        }
    }
}
