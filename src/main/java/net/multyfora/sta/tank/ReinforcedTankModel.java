package net.multyfora.sta.tank;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.fluids.tank.FluidTankCTBehaviour;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;

import net.createmod.catnip.data.Iterate;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

public class ReinforcedTankModel extends CTModel {

    private static final ModelProperty<boolean[]> CULL_PROPERTY = new ModelProperty<>();
    private static final CTSpriteShiftEntry HULL_SHIFT = CTSpriteShifter.getCT(AllCTTypes.RECTANGLE,
            ResourceLocation.fromNamespaceAndPath("sta", "block/reinforced_fluid_tank"),
            ResourceLocation.fromNamespaceAndPath("sta", "block/reinforced_fluid_tank_connected"));
    private static final CTSpriteShiftEntry TOP_SHIFT = CTSpriteShifter.getCT(AllCTTypes.RECTANGLE,
            ResourceLocation.fromNamespaceAndPath("sta", "block/reinforced_fluid_tank_top"),
            ResourceLocation.fromNamespaceAndPath("sta", "block/reinforced_fluid_tank_top_connected"));
    private static final CTSpriteShiftEntry INNER_SHIFT = CTSpriteShifter.getCT(AllCTTypes.RECTANGLE,
            ResourceLocation.fromNamespaceAndPath("sta", "block/reinforced_fluid_tank_inner"),
            ResourceLocation.fromNamespaceAndPath("sta", "block/reinforced_fluid_tank_inner_connected"));

    public ReinforcedTankModel(BakedModel original) {
        super(original, new FluidTankCTBehaviour(HULL_SHIFT, TOP_SHIFT, INNER_SHIFT));
    }

    @Override
    protected ModelData.Builder gatherModelData(ModelData.Builder builder, BlockAndTintGetter level, BlockPos pos,
            BlockState state, ModelData data) {
        builder = super.gatherModelData(builder, level, pos, state, data);
        boolean[] culled = new boolean[Direction.values().length];
        for (Direction direction : Iterate.horizontalDirections) {
            culled[direction.ordinal()] = ConnectivityHandler.isConnected(level, pos, pos.relative(direction));
        }
        return builder.with(CULL_PROPERTY, culled);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data,
            RenderType renderType) {
        if (side != null) {
            return List.of();
        }
        boolean[] culled = data.has(CULL_PROPERTY) ? data.get(CULL_PROPERTY) : null;
        List<BakedQuad> quads = new ArrayList<>();
        for (Direction direction : Iterate.directions) {
            if (culled != null && culled[direction.ordinal()]) {
                continue;
            }
            quads.addAll(super.getQuads(state, direction, rand, data, renderType));
        }
        quads.addAll(super.getQuads(state, null, rand, data, renderType));
        return quads;
    }
}
