package net.multyfora.sta.cable;

import java.util.Map;

import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.decoration.encasing.EncasedCTBehaviour;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.casing.SteelCasingClient;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

@OnlyIn(Dist.CLIENT)
public final class CableClient {

    private CableClient() {
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        Map<String, CTSpriteShiftEntry> shifts = Map.of("andesite", AllSpriteShifts.ANDESITE_CASING, "copper",
                AllSpriteShifts.COPPER_CASING, "brass", AllSpriteShifts.BRASS_CASING, "steel",
                SteelCasingClient.CASING);
        for (DeferredBlock<EncasedCableBlock> block : SplittheAtom.ENCASED_CABLES) {
            String name = block.getId().getPath();
            CTSpriteShiftEntry shift = shifts.get(name.substring(0, name.indexOf('_')));
            CreateClient.CASING_CONNECTIVITY.make(block.get(), shift,
                    (state, face) -> !CableShape.connected(state, face));
            CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(
                    ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, name),
                    model -> new CTModel(model, new EncasedCTBehaviour(shift)));
        }
    }
}
