package net.multyfora.sta.palette;

import com.simibubi.create.CreateClient;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.CTType;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import com.simibubi.create.foundation.block.connected.HorizontalCTBehaviour;
import com.simibubi.create.foundation.block.connected.RotatedPillarCTBehaviour;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@OnlyIn(Dist.CLIENT)
public final class PegmatitePaletteClient {

    public static final CTSpriteShiftEntry LAYERED = ct(AllCTTypes.HORIZONTAL_KRYPPERS, "layered");
    public static final CTSpriteShiftEntry PILLAR = ct(AllCTTypes.RECTANGLE, "pillar");
    public static final CTSpriteShiftEntry CAP = ct(AllCTTypes.OMNIDIRECTIONAL, "cap");

    private PegmatitePaletteClient() {
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        register("layered_pegmatite", new HorizontalCTBehaviour(LAYERED, CAP));
        register("pegmatite_pillar", new RotatedPillarCTBehaviour(PILLAR, CAP));
    }

    private static void register(String block, ConnectedTextureBehaviour behaviour) {
        CreateClient.MODEL_SWAPPER.getCustomBlockModels()
                .register(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, block),
                        model -> new CTModel(model, behaviour));
    }

    private static CTSpriteShiftEntry ct(CTType type, String kind) {
        String path = "block/palettes/stone_types/" + kind + "/pegmatite_cut_" + kind;
        return CTSpriteShifter.getCT(type,
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, path),
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, path + "_connected"));
    }
}
