package net.multyfora.sta.casing;

import com.simibubi.create.CreateClient;
import com.simibubi.create.content.decoration.encasing.EncasedCTBehaviour;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;

import net.multyfora.sta.SplittheAtom;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@OnlyIn(Dist.CLIENT)
public class SteelCasingClient {

    public static final CTSpriteShiftEntry CASING = CTSpriteShifter.getCT(
            AllCTTypes.OMNIDIRECTIONAL,
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/steel_casing"),
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "block/steel_casing_connected"));

    public static final ConnectedTextureBehaviour BEHAVIOUR = new EncasedCTBehaviour(CASING);

    public static void onClientSetup(FMLClientSetupEvent event) {
        CreateClient.CASING_CONNECTIVITY.makeCasing(SplittheAtom.STEEL_CASING.get(), CASING);
        CreateClient.CASING_CONNECTIVITY.makeCasing(SplittheAtom.STEEL_VAT.get(), CASING);
        CreateClient.MODEL_SWAPPER.getCustomBlockModels()
                .register(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "steel_casing"),
                        model -> new CTModel(model, BEHAVIOUR));
        CreateClient.MODEL_SWAPPER.getCustomBlockModels()
                .register(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "steel_vat"),
                        model -> new CTModel(model, BEHAVIOUR));
    }
}
