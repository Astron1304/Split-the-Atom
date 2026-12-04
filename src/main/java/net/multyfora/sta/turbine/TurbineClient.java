package net.multyfora.sta.turbine;

import net.multyfora.sta.SplittheAtom;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class TurbineClient {

    private TurbineClient() {
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            SimpleBlockEntityVisualizer.builder(SplittheAtom.TURBINE_ROTOR_ENTITY.get())
                    .factory(TurbineVisual::new)
                    .skipVanillaRender(be -> true)
                    .apply();
            SimpleBlockEntityVisualizer.builder(SplittheAtom.TURBINE_GENERATOR_ENTITY.get())
                    .factory(TurbineVisual::new)
                    .skipVanillaRender(be -> true)
                    .apply();
        });
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(SplittheAtom.TURBINE_ROTOR_ENTITY.get(), TurbineRenderer.Kinetic::new);
        event.registerBlockEntityRenderer(SplittheAtom.TURBINE_GENERATOR_ENTITY.get(), TurbineRenderer.Kinetic::new);
        event.registerBlockEntityRenderer(SplittheAtom.TURBINE_STEAM_CHEST_ENTITY.get(), TurbineRenderer.Chest::new);
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (PartialModel model : TurbinePieces.OWN_MODELS) {
            event.register(ModelResourceLocation.standalone(model.modelLocation()));
        }
    }
}
