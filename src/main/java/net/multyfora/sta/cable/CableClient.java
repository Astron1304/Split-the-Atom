package net.multyfora.sta.cable;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.decoration.encasing.EncasedCTBehaviour;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.casing.SteelCasingClient;
import net.multyfora.sta.reactor.ReactorHeatPipeBlock;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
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
                SteelCasingClient.CASING, "railway", AllSpriteShifts.RAILWAY_CASING_SIDE, "shadow_steel",
                AllSpriteShifts.SHADOW_STEEL_CASING, "refined_radiance", AllSpriteShifts.REFINED_RADIANCE_CASING);
        for (DeferredBlock<EncasedCableBlock> block : SplittheAtom.ENCASED_CABLES) {
            String name = block.getId().getPath();
            CTSpriteShiftEntry shift = shifts.get(name.substring(0, name.length() - "_encased_cable".length()));
            CTSpriteShiftEntry end = shift == AllSpriteShifts.RAILWAY_CASING_SIDE ? AllSpriteShifts.RAILWAY_CASING
                    : shift;
            CreateClient.CASING_CONNECTIVITY.make(block.get(), shift,
                    (state, face) -> !CableShape.connected(state, face));
            CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(
                    ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, name),
                    model -> new CTModel(model, new LayeredBehaviour(shift, end)));
        }
        CreateClient.CASING_CONNECTIVITY.make(SplittheAtom.ENCASED_HEAT_PIPE.get(), AllSpriteShifts.COPPER_CASING,
                (state, face) -> !state.getValue(ReactorHeatPipeBlock.SIDES.get(face)).connected());
        CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(SplittheAtom.ENCASED_HEAT_PIPE.getId(),
                model -> new CTModel(model, new EncasedCTBehaviour(AllSpriteShifts.COPPER_CASING)));
    }

    private static final class LayeredBehaviour extends EncasedCTBehaviour {

        private final CTSpriteShiftEntry end;

        LayeredBehaviour(CTSpriteShiftEntry side, CTSpriteShiftEntry end) {
            super(side);
            this.end = end;
        }

        @Override
        public CTSpriteShiftEntry getShift(BlockState state, Direction direction, @Nullable TextureAtlasSprite sprite) {
            return direction.getAxis().isVertical() ? end : super.getShift(state, direction, sprite);
        }
    }
}
