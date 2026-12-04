package net.multyfora.sta.cable;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.content.decoration.bracket.BracketedBlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.model.BakedModelWrapperWithData;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

@OnlyIn(Dist.CLIENT)
public class CableModel extends BakedModelWrapperWithData {

    private static final ModelProperty<BakedModel> BRACKET = new ModelProperty<>();

    public CableModel(BakedModel template) {
        super(template);
    }

    @Override
    protected ModelData.Builder gatherModelData(ModelData.Builder builder, BlockAndTintGetter level, BlockPos pos,
            BlockState state, ModelData blockEntityData) {
        BracketedBlockEntityBehaviour behaviour = BlockEntityBehaviour.get(level, pos,
                BracketedBlockEntityBehaviour.TYPE);
        if (behaviour != null && behaviour.getBracket() != null) {
            builder.with(BRACKET, Minecraft.getInstance().getBlockRenderer().getBlockModel(behaviour.getBracket()));
        }
        return builder;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        BakedModel bracket = data.get(BRACKET);
        ChunkRenderTypeSet own = super.getRenderTypes(state, rand, data);
        return bracket == null ? own : ChunkRenderTypeSet.union(own, bracket.getRenderTypes(state, rand, data));
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData data,
            RenderType renderType) {
        BakedModel bracket = data.get(BRACKET);
        if (bracket == null) {
            return super.getQuads(state, side, rand, data, renderType);
        }
        List<BakedQuad> quads = new ArrayList<>();
        if (renderType == null || super.getRenderTypes(state, rand, data).contains(renderType)) {
            quads.addAll(super.getQuads(state, side, rand, data, renderType));
        }
        if (renderType == null || bracket.getRenderTypes(state, rand, data).contains(renderType)) {
            quads.addAll(bracket.getQuads(state, side, rand, data, renderType));
        }
        return quads;
    }
}
